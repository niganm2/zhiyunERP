package com.zhiyun.erp.production.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.api.client.InventoryClient;
import com.zhiyun.erp.api.client.PlatformClient;
import com.zhiyun.erp.api.dto.LocationOptionDTO;
import com.zhiyun.erp.api.dto.MaterialOptionDTO;
import com.zhiyun.erp.api.dto.StockOutboundCostDTO;
import com.zhiyun.erp.api.dto.StockOutboundLineDTO;
import com.zhiyun.erp.api.dto.StockOutboundRequest;
import com.zhiyun.erp.api.dto.WarehouseDTO;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.production.dto.IssueLineSaveDTO;
import com.zhiyun.erp.production.dto.IssueQuery;
import com.zhiyun.erp.production.dto.IssueSaveDTO;
import com.zhiyun.erp.production.entity.PrdMaterialIssue;
import com.zhiyun.erp.production.entity.PrdMaterialIssueLine;
import com.zhiyun.erp.production.entity.PrdWorkOrder;
import com.zhiyun.erp.production.entity.PrdWorkOrderLine;
import com.zhiyun.erp.production.mapper.PrdMaterialIssueLineMapper;
import com.zhiyun.erp.production.mapper.PrdMaterialIssueMapper;
import com.zhiyun.erp.production.mapper.PrdWorkOrderLineMapper;
import com.zhiyun.erp.production.mapper.PrdWorkOrderMapper;
import com.zhiyun.erp.production.vo.IssueLineVO;
import com.zhiyun.erp.production.vo.IssueVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 生产领料单服务：按工单领用原材料，审核时扣减库存并回写工单行已领用数量。
 *
 * 状态机：0 草稿 → 1 已领料（终态）。
 * 审核三联动：① 工单行 issued_qty 累加（条件更新防超领） → ② Feign 调库存出库（bizType=3）
 * → ③ 领料单置已领料、工单推进为生产中并记录实际开工时间。
 */
@Service
@RequiredArgsConstructor
public class PrdMaterialIssueService {

    /** 领料单状态：草稿 */
    private static final int STATUS_DRAFT = 0;

    /** 领料单状态：已领料，终态 */
    private static final int STATUS_ISSUED = 1;

    /** 工单状态：已下达 */
    private static final int WORK_ORDER_RELEASED = 1;

    /** 工单状态：生产中 */
    private static final int WORK_ORDER_IN_PRODUCTION = 2;

    /** 库存出库业务类型：生产领料 */
    private static final int STOCK_BIZ_TYPE_PRD_ISSUE = 3;

    /** 当前阶段未接入登录，创建人 / 更新人固定为 0 */
    private static final Long CURRENT_USER_ID = 0L;

    private final PrdMaterialIssueMapper prdMaterialIssueMapper;
    private final PrdMaterialIssueLineMapper prdMaterialIssueLineMapper;
    private final PrdWorkOrderMapper prdWorkOrderMapper;
    private final PrdWorkOrderLineMapper prdWorkOrderLineMapper;
    private final PlatformClient platformClient;
    private final InventoryClient inventoryClient;
    private final DocNoService docNoService;

    /**
     * 分页查询领料单。
     * 明细行数一次 IN 查询后内存分组统计；工单号、产出物料名称、仓库信息批量补齐。
     */
    public PageResult<IssueVO> page(IssueQuery query) {
        Page<PrdMaterialIssue> page = new Page<>(query.getPageNo(), query.getPageSize());

        LambdaQueryWrapper<PrdMaterialIssue> wrapper = new LambdaQueryWrapper<PrdMaterialIssue>()
                .like(StringUtils.hasText(query.getKeyword()), PrdMaterialIssue::getIssueNo, query.getKeyword())
                .eq(query.getWorkOrderId() != null, PrdMaterialIssue::getWorkOrderId, query.getWorkOrderId())
                .eq(query.getWarehouseId() != null, PrdMaterialIssue::getWarehouseId, query.getWarehouseId())
                .eq(query.getStatus() != null, PrdMaterialIssue::getStatus, query.getStatus())
                .ge(query.getDateFrom() != null, PrdMaterialIssue::getIssueDate, query.getDateFrom())
                .le(query.getDateTo() != null, PrdMaterialIssue::getIssueDate, query.getDateTo())
                .orderByDesc(PrdMaterialIssue::getIssueDate)
                .orderByDesc(PrdMaterialIssue::getCreateTime);

        prdMaterialIssueMapper.selectPage(page, wrapper);

        List<PrdMaterialIssue> records = page.getRecords();
        if (records.isEmpty()) {
            return PageResult.of(0, page.getCurrent(), page.getSize(), List.of());
        }

        List<Long> issueIds = records.stream().map(PrdMaterialIssue::getId).toList();
        List<Long> workOrderIds = records.stream().map(PrdMaterialIssue::getWorkOrderId).distinct().toList();
        Map<Long, Long> lineCountMap = countLines(issueIds);
        Map<Long, PrdWorkOrder> workOrderMap = loadWorkOrderMap(workOrderIds);
        Map<Long, MaterialOptionDTO> materialMap = loadMaterialMap();
        Map<Long, WarehouseDTO> warehouseMap = loadWarehouseMap();

        List<IssueVO> vos = records.stream()
                .map(issue -> toVO(issue, workOrderMap.get(issue.getWorkOrderId()), materialMap, warehouseMap,
                        lineCountMap.getOrDefault(issue.getId(), 0L)))
                .toList();

        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), vos);
    }

    /**
     * 查询领料单详情：头部 + 领料明细，物料、货位、工单信息补齐。
     */
    public IssueVO getDetail(Long id) {
        PrdMaterialIssue issue = prdMaterialIssueMapper.selectById(id);
        if (issue == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "生产领料单不存在");
        }

        List<PrdMaterialIssueLine> lines = prdMaterialIssueLineMapper.selectList(
                new LambdaQueryWrapper<PrdMaterialIssueLine>()
                        .eq(PrdMaterialIssueLine::getIssueId, id)
                        .orderByAsc(PrdMaterialIssueLine::getLineNo));

        PrdWorkOrder workOrder = prdWorkOrderMapper.selectById(issue.getWorkOrderId());
        Map<Long, MaterialOptionDTO> materialMap = loadMaterialMap();
        Map<Long, WarehouseDTO> warehouseMap = loadWarehouseMap();
        Map<Long, LocationOptionDTO> locationMap = loadLocationMap();
        Map<Long, Integer> sourceLineNoMap = loadSourceLineNoMap(issue.getWorkOrderId());

        IssueVO vo = toVO(issue, workOrder, materialMap, warehouseMap, (long) lines.size());
        vo.setLines(lines.stream()
                .map(line -> toLineVO(line, materialMap, locationMap, sourceLineNoMap))
                .toList());
        return vo;
    }

    /**
     * 新增领料单：校验来源工单可领料、仓库启用、明细不超过剩余需求，生成单号后写入。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(IssueSaveDTO dto) {
        PrdWorkOrder order = checkWorkOrderIssueable(dto.getWorkOrderId());
        validateWarehouse(dto.getWarehouseId());
        Map<Long, PrdWorkOrderLine> workOrderLineMap = loadWorkOrderLineMap(order.getId());
        validateLines(dto.getLines(), workOrderLineMap);

        PrdMaterialIssue issue = new PrdMaterialIssue();
        issue.setIssueNo(docNoService.nextIssueNo());
        issue.setWorkOrderId(order.getId());
        issue.setWarehouseId(dto.getWarehouseId());
        issue.setIssueDate(dto.getIssueDate());
        issue.setStatus(STATUS_DRAFT);
        issue.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        issue.setCreateBy(CURRENT_USER_ID);
        issue.setUpdateBy(CURRENT_USER_ID);

        prdMaterialIssueMapper.insert(issue);
        insertLines(issue.getId(), dto.getLines());

        return issue.getId();
    }

    /**
     * 修改领料单：只有草稿可改，明细全量替换；条件更新带 status=0 防并发。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(IssueSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "生产领料单 ID 不能为空");
        }
        PrdMaterialIssue issue = prdMaterialIssueMapper.selectById(dto.getId());
        if (issue == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "生产领料单不存在");
        }
        if (issue.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以修改");
        }

        PrdWorkOrder order = checkWorkOrderIssueable(dto.getWorkOrderId());
        validateWarehouse(dto.getWarehouseId());
        Map<Long, PrdWorkOrderLine> workOrderLineMap = loadWorkOrderLineMap(order.getId());
        validateLines(dto.getLines(), workOrderLineMap);

        int rows = prdMaterialIssueMapper.update(null, new LambdaUpdateWrapper<PrdMaterialIssue>()
                .eq(PrdMaterialIssue::getId, dto.getId())
                .eq(PrdMaterialIssue::getStatus, STATUS_DRAFT)
                .set(PrdMaterialIssue::getWorkOrderId, order.getId())
                .set(PrdMaterialIssue::getWarehouseId, dto.getWarehouseId())
                .set(PrdMaterialIssue::getIssueDate, dto.getIssueDate())
                .set(PrdMaterialIssue::getRemark, dto.getRemark() == null ? "" : dto.getRemark())
                .set(PrdMaterialIssue::getUpdateBy, CURRENT_USER_ID));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "领料单状态已变化，请刷新后重试");
        }

        prdMaterialIssueLineMapper.delete(new LambdaQueryWrapper<PrdMaterialIssueLine>()
                .eq(PrdMaterialIssueLine::getIssueId, dto.getId()));
        insertLines(dto.getId(), dto.getLines());
    }

    /**
     * 删除领料单：只有草稿可删；主表逻辑删除，明细物理删除。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        PrdMaterialIssue issue = prdMaterialIssueMapper.selectById(id);
        if (issue == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "生产领料单不存在");
        }
        if (issue.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以删除");
        }

        prdMaterialIssueMapper.deleteById(id);
        prdMaterialIssueLineMapper.delete(new LambdaQueryWrapper<PrdMaterialIssueLine>()
                .eq(PrdMaterialIssueLine::getIssueId, id));
    }

    /**
     * 审核领料：0 → 1，同时扣减库存并推进工单。
     * ① 工单行 issued_qty 条件累加（issued_qty + 本次数量 <= require_qty），并发下也不会超领；
     * ② Feign 调库存出库，业务类型 3（生产领料）；库存不足返回 409，本地更新随之回滚；
     * ③ 领料单置已领料，工单推进为生产中；首次领料写入实际开工时间。
     */
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id) {
        PrdMaterialIssue issue = prdMaterialIssueMapper.selectById(id);
        if (issue == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "生产领料单不存在");
        }
        if (issue.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以审核领料");
        }

        PrdWorkOrder order = checkWorkOrderIssueable(issue.getWorkOrderId());
        validateWarehouse(issue.getWarehouseId());

        List<PrdMaterialIssueLine> lines = prdMaterialIssueLineMapper.selectList(
                new LambdaQueryWrapper<PrdMaterialIssueLine>()
                        .eq(PrdMaterialIssueLine::getIssueId, id)
                        .orderByAsc(PrdMaterialIssueLine::getLineNo));
        if (lines.isEmpty()) {
            throw new BusinessException(ResultCode.CONFLICT, "领料单没有明细，不能审核");
        }

        Map<Long, PrdWorkOrderLine> workOrderLineMap = loadWorkOrderLineMap(order.getId());

        // ① 回写工单行已领用数量：条件更新保证累计领用不超需求
        for (PrdMaterialIssueLine line : lines) {
            PrdWorkOrderLine source = workOrderLineMap.get(line.getSourceLineId());
            if (source == null) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "来源工单用料行不存在：" + line.getSourceLineId());
            }
            if (!source.getMaterialId().equals(line.getMaterialId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "第 " + line.getLineNo() + " 行领用物料与工单用料行不一致");
            }
            int updated = prdWorkOrderLineMapper.update(null, new LambdaUpdateWrapper<PrdWorkOrderLine>()
                    .eq(PrdWorkOrderLine::getId, source.getId())
                    .apply("issued_qty + {0} <= require_qty", line.getQty())
                    .setSql("issued_qty = issued_qty + " + line.getQty().toPlainString()));
            if (updated == 0) {
                throw new BusinessException(ResultCode.CONFLICT,
                        "工单用料行 " + source.getLineNo() + " 剩余可领数量不足，请刷新后调整");
            }
        }

        // ② Feign 库存出库：显式判断返回 code（业务异常是 HTTP 200 + code 409）
        StockOutboundRequest request = new StockOutboundRequest();
        request.setBizType(STOCK_BIZ_TYPE_PRD_ISSUE);
        request.setBizDocNo(issue.getIssueNo());
        request.setOperator(String.valueOf(CURRENT_USER_ID));
        request.setLines(lines.stream().map(line -> {
            StockOutboundLineDTO l = new StockOutboundLineDTO();
            l.setLineNo(line.getLineNo());
            l.setMaterialId(line.getMaterialId());
            l.setWarehouseId(issue.getWarehouseId());
            l.setLocationId(line.getLocationId() == null ? 0L : line.getLocationId());
            l.setQty(line.getQty());
            return l;
        }).toList());
        Result<List<StockOutboundCostDTO>> result = inventoryClient.outbound(request);
        if (result == null || result.getCode() != 200) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "库存出库失败：" + (result == null ? "库存服务无响应" : result.getMessage()));
        }

        // ③ 领料单置为已领料
        int rows = prdMaterialIssueMapper.update(null, new LambdaUpdateWrapper<PrdMaterialIssue>()
                .eq(PrdMaterialIssue::getId, id)
                .eq(PrdMaterialIssue::getStatus, STATUS_DRAFT)
                .set(PrdMaterialIssue::getStatus, STATUS_ISSUED)
                .set(PrdMaterialIssue::getUpdateBy, CURRENT_USER_ID));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "领料单状态已变化，请刷新后重试");
        }

        // ④ 推进工单：1 → 2；首次领料时写入实际开工时间，已开工则只改状态
        int started = prdWorkOrderMapper.update(null, new LambdaUpdateWrapper<PrdWorkOrder>()
                .eq(PrdWorkOrder::getId, order.getId())
                .in(PrdWorkOrder::getStatus, WORK_ORDER_RELEASED, WORK_ORDER_IN_PRODUCTION)
                .isNull(PrdWorkOrder::getActualStart)
                .set(PrdWorkOrder::getStatus, WORK_ORDER_IN_PRODUCTION)
                .set(PrdWorkOrder::getActualStart, LocalDateTime.now())
                .set(PrdWorkOrder::getUpdateBy, CURRENT_USER_ID));
        if (started == 0) {
            prdWorkOrderMapper.update(null, new LambdaUpdateWrapper<PrdWorkOrder>()
                    .eq(PrdWorkOrder::getId, order.getId())
                    .in(PrdWorkOrder::getStatus, WORK_ORDER_RELEASED, WORK_ORDER_IN_PRODUCTION)
                    .set(PrdWorkOrder::getStatus, WORK_ORDER_IN_PRODUCTION)
                    .set(PrdWorkOrder::getUpdateBy, CURRENT_USER_ID));
        }
    }

    /**
     * 校验来源工单允许领料：必须存在且处于已下达 / 生产中；草稿、已完工、已关闭均不允许。
     */
    private PrdWorkOrder checkWorkOrderIssueable(Long workOrderId) {
        PrdWorkOrder order = prdWorkOrderMapper.selectById(workOrderId);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "来源生产工单不存在");
        }
        if (order.getStatus() == null || order.getStatus() < WORK_ORDER_RELEASED
                || order.getStatus() > WORK_ORDER_IN_PRODUCTION) {
            throw new BusinessException(ResultCode.CONFLICT, "只有已下达或生产中的工单可以领料");
        }
        return order;
    }

    /**
     * 领料仓库校验：必须存在且启用。
     */
    private void validateWarehouse(Long warehouseId) {
        if (!loadWarehouseMap().containsKey(warehouseId)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "领料仓库不存在或已停用");
        }
    }

    /**
     * 明细校验：来源行属于本工单、物料一致、同一来源行不重复、领用数量不超剩余需求。
     */
    private void validateLines(List<IssueLineSaveDTO> lines, Map<Long, PrdWorkOrderLine> workOrderLineMap) {
        Set<Long> sourceLineIds = new HashSet<>();
        for (IssueLineSaveDTO line : lines) {
            PrdWorkOrderLine source = workOrderLineMap.get(line.getSourceLineId());
            if (source == null) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "来源工单用料行不存在：" + line.getSourceLineId());
            }
            if (!source.getMaterialId().equals(line.getMaterialId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "领用物料与来源工单用料行不一致");
            }
            if (!sourceLineIds.add(line.getSourceLineId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "同一工单用料行不能重复领料");
            }
            BigDecimal issuedQty = source.getIssuedQty() == null ? BigDecimal.ZERO : source.getIssuedQty();
            BigDecimal remain = source.getRequireQty().subtract(issuedQty);
            if (line.getQty().compareTo(remain) > 0) {
                throw new BusinessException(ResultCode.CONFLICT,
                        "工单用料行 " + source.getLineNo() + " 剩余可领 "
                                + remain.stripTrailingZeros().toPlainString()
                                + "，本次领用 " + line.getQty().stripTrailingZeros().toPlainString());
            }
        }
    }

    /**
     * 批量插入领料明细：行号按提交顺序从 1 递增。
     */
    private void insertLines(Long issueId, List<IssueLineSaveDTO> lines) {
        int lineNo = 1;
        for (IssueLineSaveDTO dto : lines) {
            PrdMaterialIssueLine line = new PrdMaterialIssueLine();
            line.setIssueId(issueId);
            line.setMaterialId(dto.getMaterialId());
            line.setQty(dto.getQty());
            line.setSourceLineId(dto.getSourceLineId());
            line.setLocationId(dto.getLocationId() == null ? 0L : dto.getLocationId());
            line.setLineNo(lineNo++);
            prdMaterialIssueLineMapper.insert(line);
        }
    }

    /**
     * 按当前页领料单 ID 批量统计明细行数，一次查询后在内存分组，避免 N+1。
     */
    private Map<Long, Long> countLines(List<Long> issueIds) {
        List<PrdMaterialIssueLine> lines = prdMaterialIssueLineMapper.selectList(
                new LambdaQueryWrapper<PrdMaterialIssueLine>()
                        .select(PrdMaterialIssueLine::getIssueId)
                        .in(PrdMaterialIssueLine::getIssueId, issueIds));
        return lines.stream()
                .collect(Collectors.groupingBy(PrdMaterialIssueLine::getIssueId, Collectors.counting()));
    }

    /**
     * 批量查询工单，转成 id → 工单 的映射，用于列表展示工单号与产出物料。
     */
    private Map<Long, PrdWorkOrder> loadWorkOrderMap(List<Long> workOrderIds) {
        if (workOrderIds.isEmpty()) {
            return Map.of();
        }
        return prdWorkOrderMapper.selectBatchIds(workOrderIds).stream()
                .collect(Collectors.toMap(PrdWorkOrder::getId, Function.identity(), (a, b) -> a));
    }

    /**
     * 查询工单用料明细，转成 id → 用料行 的映射。
     */
    private Map<Long, PrdWorkOrderLine> loadWorkOrderLineMap(Long workOrderId) {
        List<PrdWorkOrderLine> lines = prdWorkOrderLineMapper.selectList(
                new LambdaQueryWrapper<PrdWorkOrderLine>()
                        .eq(PrdWorkOrderLine::getWorkOrderId, workOrderId));
        return lines.stream()
                .collect(Collectors.toMap(PrdWorkOrderLine::getId, Function.identity(), (a, b) -> a));
    }

    /**
     * 查询工单用料行号，转成 用料行 ID → 行号 的映射，详情展示来源行号。
     */
    private Map<Long, Integer> loadSourceLineNoMap(Long workOrderId) {
        return prdWorkOrderLineMapper.selectList(new LambdaQueryWrapper<PrdWorkOrderLine>()
                        .eq(PrdWorkOrderLine::getWorkOrderId, workOrderId))
                .stream()
                .collect(Collectors.toMap(PrdWorkOrderLine::getId, PrdWorkOrderLine::getLineNo, (a, b) -> a));
    }

    /**
     * 拉取启用物料，转成 id → DTO 的映射。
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
     * 拉取启用仓库，转成 id → DTO 的映射。
     */
    private Map<Long, WarehouseDTO> loadWarehouseMap() {
        Result<List<WarehouseDTO>> result = platformClient.listWarehouseOptions();
        if (result == null || result.getData() == null) {
            return Map.of();
        }
        return result.getData().stream()
                .collect(Collectors.toMap(WarehouseDTO::getId, Function.identity(), (a, b) -> a));
    }

    /**
     * 拉取启用货位，转成 id → DTO 的映射。
     */
    private Map<Long, LocationOptionDTO> loadLocationMap() {
        Result<List<LocationOptionDTO>> result = platformClient.listLocationOptions(null);
        if (result == null || result.getData() == null) {
            return Map.of();
        }
        return result.getData().stream()
                .collect(Collectors.toMap(LocationOptionDTO::getId, Function.identity(), (a, b) -> a));
    }

    /**
     * 领料单实体转 VO，并用工单、物料、仓库映射补齐展示字段。
     */
    private IssueVO toVO(PrdMaterialIssue issue, PrdWorkOrder workOrder,
                         Map<Long, MaterialOptionDTO> materialMap,
                         Map<Long, WarehouseDTO> warehouseMap, long lineCount) {
        IssueVO vo = new IssueVO();
        vo.setId(issue.getId());
        vo.setIssueNo(issue.getIssueNo());
        vo.setWorkOrderId(issue.getWorkOrderId());
        vo.setWarehouseId(issue.getWarehouseId());
        vo.setIssueDate(issue.getIssueDate());
        vo.setStatus(issue.getStatus());
        vo.setRemark(issue.getRemark());
        vo.setCreateTime(issue.getCreateTime());
        vo.setLineCount((int) lineCount);

        if (workOrder != null) {
            vo.setWorkOrderNo(workOrder.getWoNo());
            MaterialOptionDTO product = materialMap.get(workOrder.getMaterialId());
            if (product != null) {
                vo.setProductName(product.getMaterialName());
            }
        }
        WarehouseDTO warehouse = warehouseMap.get(issue.getWarehouseId());
        if (warehouse != null) {
            vo.setWarehouseCode(warehouse.getWarehouseCode());
            vo.setWarehouseName(warehouse.getWarehouseName());
        }
        return vo;
    }

    /**
     * 领料明细实体转 VO，补齐物料、货位、来源行号。
     */
    private IssueLineVO toLineVO(PrdMaterialIssueLine line, Map<Long, MaterialOptionDTO> materialMap,
                                 Map<Long, LocationOptionDTO> locationMap,
                                 Map<Long, Integer> sourceLineNoMap) {
        IssueLineVO vo = new IssueLineVO();
        vo.setId(line.getId());
        vo.setIssueId(line.getIssueId());
        vo.setMaterialId(line.getMaterialId());
        vo.setQty(line.getQty());
        vo.setSourceLineId(line.getSourceLineId());
        vo.setSourceLineNo(sourceLineNoMap.get(line.getSourceLineId()));
        vo.setLocationId(line.getLocationId());
        vo.setLineNo(line.getLineNo());

        MaterialOptionDTO material = materialMap.get(line.getMaterialId());
        if (material != null) {
            vo.setMaterialCode(material.getMaterialCode());
            vo.setMaterialName(material.getMaterialName());
            vo.setSpec(material.getSpec());
            vo.setUnitName(material.getUnitName());
        }
        LocationOptionDTO location = locationMap.get(line.getLocationId());
        if (location != null) {
            vo.setLocationCode(location.getLocationCode());
            vo.setLocationName(location.getLocationName());
        }
        return vo;
    }
}
