package com.zhiyun.erp.production.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.api.client.PlatformClient;
import com.zhiyun.erp.api.dto.MaterialOptionDTO;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.production.dto.WorkOrderLineSaveDTO;
import com.zhiyun.erp.production.dto.WorkOrderQuery;
import com.zhiyun.erp.production.dto.WorkOrderSaveDTO;
import com.zhiyun.erp.production.entity.PrdWorkOrder;
import com.zhiyun.erp.production.entity.PrdWorkOrderLine;
import com.zhiyun.erp.production.mapper.PrdWorkOrderLineMapper;
import com.zhiyun.erp.production.mapper.PrdWorkOrderMapper;
import com.zhiyun.erp.production.vo.WorkOrderLineVO;
import com.zhiyun.erp.production.vo.WorkOrderVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 生产工单服务：单号生成、用料明细全量替换、状态机流转、主数据 Feign 补齐。
 *
 * 状态机：0 草稿 → 1 已下达 → 2 生产中 → 3 已完工；1/2 可关闭为 4。
 * 只有草稿允许修改和删除，下达后明细锁定，避免已领料工单被篡改。
 */
@Service
@RequiredArgsConstructor
public class PrdWorkOrderService {

    /** 草稿：可编辑、可删除、可下达 */
    private static final int STATUS_DRAFT = 0;

    /** 已下达：明细锁定，等待领料 */
    private static final int STATUS_RELEASED = 1;

    /** 生产中：已有领料或部分完工 */
    private static final int STATUS_IN_PRODUCTION = 2;

    /** 已完工：终态 */
    private static final int STATUS_COMPLETED = 3;

    /** 已关闭：人工终止，终态 */
    private static final int STATUS_CLOSED = 4;

    /** 当前阶段未接入登录，创建人 / 更新人固定为 0 */
    private static final Long CURRENT_USER_ID = 0L;

    private final PrdWorkOrderMapper prdWorkOrderMapper;
    private final PrdWorkOrderLineMapper prdWorkOrderLineMapper;
    private final PlatformClient platformClient;
    private final DocNoService docNoService;

    /**
     * 分页查询工单。
     * 明细行数用一次 IN 查询后在内存分组统计，避免 N+1；物料信息由 Feign 批量补齐。
     */
    public PageResult<WorkOrderVO> page(WorkOrderQuery query) {
        Page<PrdWorkOrder> page = new Page<>(query.getPageNo(), query.getPageSize());

        LambdaQueryWrapper<PrdWorkOrder> wrapper = new LambdaQueryWrapper<PrdWorkOrder>()
                .like(StringUtils.hasText(query.getKeyword()), PrdWorkOrder::getWoNo, query.getKeyword())
                .eq(query.getMaterialId() != null, PrdWorkOrder::getMaterialId, query.getMaterialId())
                .eq(query.getStatus() != null, PrdWorkOrder::getStatus, query.getStatus())
                .ge(query.getDateFrom() != null, PrdWorkOrder::getPlanStart, query.getDateFrom())
                .le(query.getDateTo() != null, PrdWorkOrder::getPlanStart, query.getDateTo())
                .orderByDesc(PrdWorkOrder::getPlanStart)
                .orderByDesc(PrdWorkOrder::getCreateTime);

        prdWorkOrderMapper.selectPage(page, wrapper);

        List<PrdWorkOrder> records = page.getRecords();
        if (records.isEmpty()) {
            return PageResult.of(0, page.getCurrent(), page.getSize(), List.of());
        }

        List<Long> workOrderIds = records.stream().map(PrdWorkOrder::getId).toList();
        Map<Long, Long> lineCountMap = countLines(workOrderIds);
        Map<Long, MaterialOptionDTO> materialMap = loadMaterialMap();

        List<WorkOrderVO> vos = records.stream()
                .map(order -> toVO(order, materialMap, lineCountMap.getOrDefault(order.getId(), 0L)))
                .toList();

        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), vos);
    }

    /**
     * 查询工单详情：头部 + 用料明细，物料信息由 Feign 补齐。
     */
    public WorkOrderVO getDetail(Long id) {
        PrdWorkOrder order = prdWorkOrderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "生产工单不存在");
        }

        List<PrdWorkOrderLine> lines = prdWorkOrderLineMapper.selectList(new LambdaQueryWrapper<PrdWorkOrderLine>()
                .eq(PrdWorkOrderLine::getWorkOrderId, id)
                .orderByAsc(PrdWorkOrderLine::getLineNo));

        Map<Long, MaterialOptionDTO> materialMap = loadMaterialMap();

        WorkOrderVO vo = toVO(order, materialMap, (long) lines.size());
        vo.setLines(lines.stream().map(line -> toLineVO(line, materialMap)).toList());
        return vo;
    }

    /**
     * 新增工单：生成工单号、校验主数据，头部与用料明细在同一事务内写入。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(WorkOrderSaveDTO dto) {
        Map<Long, MaterialOptionDTO> materialMap = loadMaterialMap();
        validateHeader(dto, materialMap);

        PrdWorkOrder order = new PrdWorkOrder();
        order.setWoNo(docNoService.nextWorkOrderNo());
        order.setMaterialId(dto.getMaterialId());
        // 当前阶段不关联 BOM，用料明细由前端手填，bomId 固定 0
        order.setBomId(0L);
        order.setPlanQty(dto.getPlanQty());
        order.setFinishedQty(BigDecimal.ZERO);
        order.setPlanStart(dto.getPlanStart());
        order.setPlanEnd(dto.getPlanEnd());
        order.setStatus(STATUS_DRAFT);
        order.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        order.setCreateBy(CURRENT_USER_ID);
        order.setUpdateBy(CURRENT_USER_ID);

        prdWorkOrderMapper.insert(order);
        insertLines(order.getId(), dto.getLines());

        return order.getId();
    }

    /**
     * 修改工单：只有草稿可改，明细全量替换。
     * 条件里带 status=0，防止「编辑时工单刚被下达」造成的并发覆盖。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(WorkOrderSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "生产工单 ID 不能为空");
        }
        PrdWorkOrder order = prdWorkOrderMapper.selectById(dto.getId());
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "生产工单不存在");
        }
        if (order.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以修改");
        }

        Map<Long, MaterialOptionDTO> materialMap = loadMaterialMap();
        validateHeader(dto, materialMap);

        int rows = prdWorkOrderMapper.update(null, new LambdaUpdateWrapper<PrdWorkOrder>()
                .eq(PrdWorkOrder::getId, dto.getId())
                .eq(PrdWorkOrder::getStatus, STATUS_DRAFT)
                .set(PrdWorkOrder::getMaterialId, dto.getMaterialId())
                .set(PrdWorkOrder::getPlanQty, dto.getPlanQty())
                .set(PrdWorkOrder::getPlanStart, dto.getPlanStart())
                .set(PrdWorkOrder::getPlanEnd, dto.getPlanEnd())
                .set(PrdWorkOrder::getRemark, dto.getRemark() == null ? "" : dto.getRemark())
                .set(PrdWorkOrder::getUpdateBy, CURRENT_USER_ID));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "工单状态已变化，请刷新后重试");
        }

        prdWorkOrderLineMapper.delete(new LambdaQueryWrapper<PrdWorkOrderLine>()
                .eq(PrdWorkOrderLine::getWorkOrderId, dto.getId()));
        insertLines(dto.getId(), dto.getLines());
    }

    /**
     * 下达工单：0 → 1。
     * 下达前再次校验产出物料与用料物料均为启用状态，防止建单后主数据被停用导致无法领料。
     */
    @Transactional(rollbackFor = Exception.class)
    public void release(Long id) {
        PrdWorkOrder order = prdWorkOrderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "生产工单不存在");
        }
        if (order.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以下达");
        }

        List<PrdWorkOrderLine> lines = prdWorkOrderLineMapper.selectList(new LambdaQueryWrapper<PrdWorkOrderLine>()
                .eq(PrdWorkOrderLine::getWorkOrderId, id));
        if (lines.isEmpty()) {
            throw new BusinessException(ResultCode.CONFLICT, "工单没有用料明细，无法下达");
        }

        Map<Long, MaterialOptionDTO> materialMap = loadMaterialMap();
        if (!materialMap.containsKey(order.getMaterialId())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "产出物料不存在或已停用，无法下达");
        }
        for (PrdWorkOrderLine line : lines) {
            if (!materialMap.containsKey(line.getMaterialId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "用料物料不存在或已停用：" + line.getMaterialId());
            }
        }

        int rows = prdWorkOrderMapper.update(null, new LambdaUpdateWrapper<PrdWorkOrder>()
                .eq(PrdWorkOrder::getId, id)
                .eq(PrdWorkOrder::getStatus, STATUS_DRAFT)
                .set(PrdWorkOrder::getStatus, STATUS_RELEASED)
                .set(PrdWorkOrder::getUpdateBy, CURRENT_USER_ID));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "工单状态已变化，请刷新后重试");
        }
    }

    /**
     * 关闭工单：1 / 2 → 4。
     * 草稿应走删除而非关闭，已完工是终态，均不允许关闭。
     */
    @Transactional(rollbackFor = Exception.class)
    public void close(Long id) {
        PrdWorkOrder order = prdWorkOrderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "生产工单不存在");
        }

        int rows = prdWorkOrderMapper.update(null, new LambdaUpdateWrapper<PrdWorkOrder>()
                .eq(PrdWorkOrder::getId, id)
                .in(PrdWorkOrder::getStatus, STATUS_RELEASED, STATUS_IN_PRODUCTION)
                .set(PrdWorkOrder::getStatus, STATUS_CLOSED)
                .set(PrdWorkOrder::getUpdateBy, CURRENT_USER_ID));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "只有已下达或生产中的工单可以关闭");
        }
    }

    /**
     * 删除工单：只有草稿可删。
     * 主表走 @TableLogic 逻辑删除留痕，明细表无 deleted 列，直接物理删除。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        PrdWorkOrder order = prdWorkOrderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "生产工单不存在");
        }
        if (order.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以删除");
        }

        prdWorkOrderMapper.deleteById(id);
        prdWorkOrderLineMapper.delete(new LambdaQueryWrapper<PrdWorkOrderLine>()
                .eq(PrdWorkOrderLine::getWorkOrderId, id));
    }

    /**
     * 头部与明细校验：产出物料启用、计划日期合法、明细物料启用且不重复。
     */
    private void validateHeader(WorkOrderSaveDTO dto, Map<Long, MaterialOptionDTO> materialMap) {
        if (!materialMap.containsKey(dto.getMaterialId())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "产出物料不存在或已停用");
        }
        if (dto.getPlanEnd().isBefore(dto.getPlanStart())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "计划完工日期不能早于计划开工日期");
        }

        Set<Long> materialIds = new HashSet<>();
        for (WorkOrderLineSaveDTO line : dto.getLines()) {
            if (!materialIds.add(line.getMaterialId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "用料明细中存在重复物料");
            }
            if (!materialMap.containsKey(line.getMaterialId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "用料物料不存在或已停用：" + line.getMaterialId());
            }
        }
    }

    /**
     * 批量插入用料明细：行号按提交顺序从 1 递增，已领用数量初始为 0。
     */
    private void insertLines(Long workOrderId, List<WorkOrderLineSaveDTO> lines) {
        int lineNo = 1;
        for (WorkOrderLineSaveDTO dto : lines) {
            PrdWorkOrderLine line = new PrdWorkOrderLine();
            line.setWorkOrderId(workOrderId);
            line.setMaterialId(dto.getMaterialId());
            line.setRequireQty(dto.getRequireQty());
            line.setIssuedQty(BigDecimal.ZERO);
            line.setLineNo(lineNo++);
            prdWorkOrderLineMapper.insert(line);
        }
    }

    /**
     * 按当前页工单 ID 批量统计明细行数，一次查询后在内存分组，避免 N+1。
     */
    private Map<Long, Long> countLines(List<Long> workOrderIds) {
        List<PrdWorkOrderLine> lines = prdWorkOrderLineMapper.selectList(new LambdaQueryWrapper<PrdWorkOrderLine>()
                .select(PrdWorkOrderLine::getWorkOrderId)
                .in(PrdWorkOrderLine::getWorkOrderId, workOrderIds));
        return lines.stream().collect(Collectors.groupingBy(PrdWorkOrderLine::getWorkOrderId, Collectors.counting()));
    }

    /**
     * 拉取启用物料，转成 id → DTO 的映射，供校验物料状态和展示物料信息。
     */
    private Map<Long, MaterialOptionDTO> loadMaterialMap() {
        Result<List<MaterialOptionDTO>> result = platformClient.listMaterialOptions();
        if (result == null || result.getData() == null) {
            return Map.of();
        }
        return result.getData().stream()
                .collect(Collectors.toMap(MaterialOptionDTO::getId, Function.identity(), (a, b) -> a));
    }

    /**
     * 主表实体转 VO，并用物料映射补齐编码、名称、规格、单位。
     */
    private WorkOrderVO toVO(PrdWorkOrder order, Map<Long, MaterialOptionDTO> materialMap, long lineCount) {
        WorkOrderVO vo = new WorkOrderVO();
        vo.setId(order.getId());
        vo.setWoNo(order.getWoNo());
        vo.setMaterialId(order.getMaterialId());
        vo.setPlanQty(order.getPlanQty());
        BigDecimal finishedQty = order.getFinishedQty() == null ? BigDecimal.ZERO : order.getFinishedQty();
        vo.setFinishedQty(finishedQty);
        vo.setRemainQty(order.getPlanQty().subtract(finishedQty));
        vo.setPlanStart(order.getPlanStart());
        vo.setPlanEnd(order.getPlanEnd());
        vo.setActualStart(order.getActualStart());
        vo.setActualEnd(order.getActualEnd());
        vo.setStatus(order.getStatus());
        vo.setRemark(order.getRemark());
        vo.setCreateTime(order.getCreateTime());
        vo.setLineCount((int) lineCount);

        MaterialOptionDTO material = materialMap.get(order.getMaterialId());
        if (material != null) {
            vo.setMaterialCode(material.getMaterialCode());
            vo.setMaterialName(material.getMaterialName());
            vo.setSpec(material.getSpec());
            vo.setUnitName(material.getUnitName());
        }
        return vo;
    }

    /**
     * 用料明细实体转 VO，并用物料映射补齐编码、名称、规格、单位。
     */
    private WorkOrderLineVO toLineVO(PrdWorkOrderLine line, Map<Long, MaterialOptionDTO> materialMap) {
        WorkOrderLineVO vo = new WorkOrderLineVO();
        vo.setId(line.getId());
        vo.setWorkOrderId(line.getWorkOrderId());
        vo.setMaterialId(line.getMaterialId());
        vo.setRequireQty(line.getRequireQty());
        BigDecimal issuedQty = line.getIssuedQty() == null ? BigDecimal.ZERO : line.getIssuedQty();
        vo.setIssuedQty(issuedQty);
        vo.setRemainQty(line.getRequireQty().subtract(issuedQty));
        vo.setLineNo(line.getLineNo());

        MaterialOptionDTO material = materialMap.get(line.getMaterialId());
        if (material != null) {
            vo.setMaterialCode(material.getMaterialCode());
            vo.setMaterialName(material.getMaterialName());
            vo.setSpec(material.getSpec());
            vo.setUnitName(material.getUnitName());
        }
        return vo;
    }
}
