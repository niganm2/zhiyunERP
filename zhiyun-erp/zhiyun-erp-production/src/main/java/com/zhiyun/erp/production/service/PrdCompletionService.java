package com.zhiyun.erp.production.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.api.client.InventoryClient;
import com.zhiyun.erp.api.client.PlatformClient;
import com.zhiyun.erp.api.dto.MaterialCostDTO;
import com.zhiyun.erp.api.dto.MaterialOptionDTO;
import com.zhiyun.erp.api.dto.StockInboundLineDTO;
import com.zhiyun.erp.api.dto.StockInboundRequest;
import com.zhiyun.erp.api.dto.WarehouseDTO;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.production.dto.CompletionQuery;
import com.zhiyun.erp.production.dto.CompletionSaveDTO;
import com.zhiyun.erp.production.entity.PrdCompletion;
import com.zhiyun.erp.production.entity.PrdMaterialIssue;
import com.zhiyun.erp.production.entity.PrdWorkOrder;
import com.zhiyun.erp.production.entity.PrdWorkOrderLine;
import com.zhiyun.erp.production.mapper.PrdCompletionMapper;
import com.zhiyun.erp.production.mapper.PrdMaterialIssueMapper;
import com.zhiyun.erp.production.mapper.PrdWorkOrderLineMapper;
import com.zhiyun.erp.production.mapper.PrdWorkOrderMapper;
import com.zhiyun.erp.production.vo.CompletionVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 完工入库服务：把工单产出的成品入库，并回写工单已完工数量、推进工单状态。
 *
 * 状态机：完工单 0 草稿 → 1 已入库（终态）；工单累计完工数量达到计划数量后转为 3 已完工。
 * 审核三联动：① 工单 finished_qty 条件累加 → ② Feign 完工入库（bizType=4，按领料成本估算单价）
 * → ③ 完工单置已入库，工单据累计完工数量推进为生产中或已完工。
 */
@Service
@RequiredArgsConstructor
public class PrdCompletionService {

    /** 完工单状态：草稿 */
    private static final int STATUS_DRAFT = 0;

    /** 完工单状态：已入库，终态 */
    private static final int STATUS_COMPLETED = 1;

    /** 工单状态：已下达 */
    private static final int WORK_ORDER_RELEASED = 1;

    /** 工单状态：生产中 */
    private static final int WORK_ORDER_IN_PRODUCTION = 2;

    /** 工单状态：已完工 */
    private static final int WORK_ORDER_COMPLETED = 3;

    /** 领料单状态：已领料（用于定位材料成本参照仓库） */
    private static final int ISSUE_STATUS_ISSUED = 1;

    /** 库存入库业务类型：生产完工入库 */
    private static final int STOCK_BIZ_TYPE_PRD_COMPLETION = 4;

    /** 当前阶段未接入登录，创建人 / 更新人固定为 0 */
    private static final Long CURRENT_USER_ID = 0L;

    private final PrdCompletionMapper prdCompletionMapper;
    private final PrdWorkOrderMapper prdWorkOrderMapper;
    private final PrdWorkOrderLineMapper prdWorkOrderLineMapper;
    private final PrdMaterialIssueMapper prdMaterialIssueMapper;
    private final PlatformClient platformClient;
    private final InventoryClient inventoryClient;
    private final DocNoService docNoService;

    /**
     * 分页查询完工单。
     * 工单号、产出物料、仓库信息批量补齐，避免 N+1。
     */
    public PageResult<CompletionVO> page(CompletionQuery query) {
        Page<PrdCompletion> page = new Page<>(query.getPageNo(), query.getPageSize());

        LambdaQueryWrapper<PrdCompletion> wrapper = new LambdaQueryWrapper<PrdCompletion>()
                .like(StringUtils.hasText(query.getKeyword()), PrdCompletion::getCompletionNo, query.getKeyword())
                .eq(query.getWorkOrderId() != null, PrdCompletion::getWorkOrderId, query.getWorkOrderId())
                .eq(query.getWarehouseId() != null, PrdCompletion::getWarehouseId, query.getWarehouseId())
                .eq(query.getStatus() != null, PrdCompletion::getStatus, query.getStatus())
                .ge(query.getDateFrom() != null, PrdCompletion::getCompleteDate, query.getDateFrom())
                .le(query.getDateTo() != null, PrdCompletion::getCompleteDate, query.getDateTo())
                .orderByDesc(PrdCompletion::getCompleteDate)
                .orderByDesc(PrdCompletion::getCreateTime);

        prdCompletionMapper.selectPage(page, wrapper);

        List<PrdCompletion> records = page.getRecords();
        if (records.isEmpty()) {
            return PageResult.of(0, page.getCurrent(), page.getSize(), List.of());
        }

        List<Long> workOrderIds = records.stream().map(PrdCompletion::getWorkOrderId).distinct().toList();
        Map<Long, PrdWorkOrder> workOrderMap = loadWorkOrderMap(workOrderIds);
        Map<Long, MaterialOptionDTO> materialMap = loadMaterialMap();
        Map<Long, WarehouseDTO> warehouseMap = loadWarehouseMap();

        List<CompletionVO> vos = records.stream()
                .map(completion -> toVO(completion, workOrderMap.get(completion.getWorkOrderId()),
                        materialMap, warehouseMap))
                .toList();

        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), vos);
    }

    /**
     * 查询完工单详情。
     */
    public CompletionVO getDetail(Long id) {
        PrdCompletion completion = prdCompletionMapper.selectById(id);
        if (completion == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "生产完工单不存在");
        }
        PrdWorkOrder workOrder = prdWorkOrderMapper.selectById(completion.getWorkOrderId());
        return toVO(completion, workOrder, loadMaterialMap(), loadWarehouseMap());
    }

    /**
     * 新增完工单：校验工单可完工、仓库启用、数量不超剩余计划量，生成单号后写草稿。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(CompletionSaveDTO dto) {
        PrdWorkOrder order = checkWorkOrderCompletable(dto.getWorkOrderId());
        validateWarehouse(dto.getWarehouseId());
        validateQty(order, dto.getQty());

        PrdCompletion completion = new PrdCompletion();
        completion.setCompletionNo(docNoService.nextCompletionNo());
        completion.setWorkOrderId(order.getId());
        completion.setWarehouseId(dto.getWarehouseId());
        completion.setQty(dto.getQty());
        // 成本在审核入库时才估算，草稿阶段固定为 0
        completion.setUnitCost(BigDecimal.ZERO);
        completion.setTotalCost(BigDecimal.ZERO);
        completion.setCompleteDate(dto.getCompleteDate());
        completion.setStatus(STATUS_DRAFT);
        completion.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        completion.setCreateBy(CURRENT_USER_ID);
        completion.setUpdateBy(CURRENT_USER_ID);

        prdCompletionMapper.insert(completion);
        return completion.getId();
    }

    /**
     * 修改完工单：只有草稿可改，条件更新带 status=0 防并发。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(CompletionSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "生产完工单 ID 不能为空");
        }
        PrdCompletion completion = prdCompletionMapper.selectById(dto.getId());
        if (completion == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "生产完工单不存在");
        }
        if (completion.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以修改");
        }

        PrdWorkOrder order = checkWorkOrderCompletable(dto.getWorkOrderId());
        validateWarehouse(dto.getWarehouseId());
        validateQty(order, dto.getQty());

        int rows = prdCompletionMapper.update(null, new LambdaUpdateWrapper<PrdCompletion>()
                .eq(PrdCompletion::getId, dto.getId())
                .eq(PrdCompletion::getStatus, STATUS_DRAFT)
                .set(PrdCompletion::getWorkOrderId, order.getId())
                .set(PrdCompletion::getWarehouseId, dto.getWarehouseId())
                .set(PrdCompletion::getQty, dto.getQty())
                .set(PrdCompletion::getCompleteDate, dto.getCompleteDate())
                .set(PrdCompletion::getRemark, dto.getRemark() == null ? "" : dto.getRemark())
                .set(PrdCompletion::getUpdateBy, CURRENT_USER_ID));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "完工单状态已变化，请刷新后重试");
        }
    }

    /**
     * 删除完工单：只有草稿可删，走逻辑删除。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        PrdCompletion completion = prdCompletionMapper.selectById(id);
        if (completion == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "生产完工单不存在");
        }
        if (completion.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以删除");
        }
        prdCompletionMapper.deleteById(id);
    }

    /**
     * 审核完工入库：0 → 1。
     * ① 工单 finished_qty 条件累加（finished_qty + 本次数量 <= plan_qty），并发下不超计划量；
     * ② 按领料成本估算单位成本：整单材料成本 / 计划数量；
     * ③ Feign 完工入库（bizType=4），库存服务增加成品库存并写台账；
     * ④ 完工单置已入库；工单累计完工达到计划数量转为已完工并写实际完工时间，否则转生产中。
     */
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id) {
        PrdCompletion completion = prdCompletionMapper.selectById(id);
        if (completion == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "生产完工单不存在");
        }
        if (completion.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以审核入库");
        }

        PrdWorkOrder order = checkWorkOrderCompletable(completion.getWorkOrderId());
        validateWarehouse(completion.getWarehouseId());
        validateQty(order, completion.getQty());

        // ① 回写工单已完工数量：条件更新保证累计完工不超计划数量
        int updated = prdWorkOrderMapper.update(null, new LambdaUpdateWrapper<PrdWorkOrder>()
                .eq(PrdWorkOrder::getId, order.getId())
                .in(PrdWorkOrder::getStatus, WORK_ORDER_RELEASED, WORK_ORDER_IN_PRODUCTION)
                .apply("finished_qty + {0} <= plan_qty", completion.getQty())
                .setSql("finished_qty = finished_qty + " + completion.getQty().toPlainString())
                .set(PrdWorkOrder::getUpdateBy, CURRENT_USER_ID));
        if (updated == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "工单状态已变化或剩余可完工数量不足，请刷新后重试");
        }

        // ② 估算单位成本：整单材料成本（需求数量 × 物料均价）/ 计划数量
        BigDecimal unitCost = estimateUnitCost(order);
        BigDecimal totalCost = completion.getQty().multiply(unitCost).setScale(2, RoundingMode.HALF_UP);

        // ③ Feign 完工入库：显式判断返回 code（业务异常是 HTTP 200 + code 409）
        StockInboundLineDTO line = new StockInboundLineDTO();
        line.setLineNo(1);
        line.setMaterialId(order.getMaterialId());
        line.setWarehouseId(completion.getWarehouseId());
        // 成品入库不指定货位，交由仓库统一管理
        line.setLocationId(0L);
        line.setQty(completion.getQty());
        line.setUnitCost(unitCost);

        StockInboundRequest request = new StockInboundRequest();
        request.setBizType(STOCK_BIZ_TYPE_PRD_COMPLETION);
        request.setBizDocNo(completion.getCompletionNo());
        request.setOperator(String.valueOf(CURRENT_USER_ID));
        request.setLines(List.of(line));

        Result<Void> result = inventoryClient.inbound(request);
        if (result == null || result.getCode() != 200) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "完工入库失败：" + (result == null ? "库存服务无响应" : result.getMessage()));
        }

        // ④ 完工单置为已入库，写入估算成本
        int rows = prdCompletionMapper.update(null, new LambdaUpdateWrapper<PrdCompletion>()
                .eq(PrdCompletion::getId, id)
                .eq(PrdCompletion::getStatus, STATUS_DRAFT)
                .set(PrdCompletion::getStatus, STATUS_COMPLETED)
                .set(PrdCompletion::getUnitCost, unitCost)
                .set(PrdCompletion::getTotalCost, totalCost)
                .set(PrdCompletion::getUpdateBy, CURRENT_USER_ID));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "完工单状态已变化，请刷新后重试");
        }

        // ⑤ 工单推进：累计完工达到计划数量 → 已完工；否则进入生产中
        PrdWorkOrder fresh = prdWorkOrderMapper.selectById(order.getId());
        if (fresh.getFinishedQty() != null && fresh.getFinishedQty().compareTo(fresh.getPlanQty()) >= 0) {
            prdWorkOrderMapper.update(null, new LambdaUpdateWrapper<PrdWorkOrder>()
                    .eq(PrdWorkOrder::getId, order.getId())
                    .in(PrdWorkOrder::getStatus, WORK_ORDER_RELEASED, WORK_ORDER_IN_PRODUCTION)
                    .set(PrdWorkOrder::getStatus, WORK_ORDER_COMPLETED)
                    .set(PrdWorkOrder::getActualEnd, LocalDateTime.now())
                    .set(PrdWorkOrder::getUpdateBy, CURRENT_USER_ID));
        } else {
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
    }

    /**
     * 校验来源工单允许完工：必须存在且处于已下达 / 生产中；草稿、已完工、已关闭均不允许。
     */
    private PrdWorkOrder checkWorkOrderCompletable(Long workOrderId) {
        PrdWorkOrder order = prdWorkOrderMapper.selectById(workOrderId);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "来源生产工单不存在");
        }
        if (order.getStatus() == null || order.getStatus() < WORK_ORDER_RELEASED
                || order.getStatus() > WORK_ORDER_IN_PRODUCTION) {
            throw new BusinessException(ResultCode.CONFLICT, "只有已下达或生产中的工单可以完工入库");
        }
        return order;
    }

    /**
     * 完工数量校验：本次数量不得超过计划数量减去已完工数量。
     */
    private void validateQty(PrdWorkOrder order, BigDecimal qty) {
        BigDecimal finishedQty = order.getFinishedQty() == null ? BigDecimal.ZERO : order.getFinishedQty();
        BigDecimal remain = order.getPlanQty().subtract(finishedQty);
        if (remain.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(ResultCode.CONFLICT, "工单已全部完工，无需再次入库");
        }
        if (qty.compareTo(remain) > 0) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "剩余可完工数量为 " + remain.stripTrailingZeros().toPlainString()
                            + "，本次完工 " + qty.stripTrailingZeros().toPlainString());
        }
    }

    /**
     * 完工仓库校验：必须存在且启用。
     */
    private void validateWarehouse(Long warehouseId) {
        if (!loadWarehouseMap().containsKey(warehouseId)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "入库仓库不存在或已停用");
        }
    }

    /**
     * 估算成品单位成本：整单材料成本 / 计划数量。
     * 材料成本 = Σ(工单需求数量 × 该物料在领料仓库的移动加权平均单价)；
     * 参照仓库取该工单最近一次已领料单的仓库，未领料时成本按 0 暂估。
     */
    private BigDecimal estimateUnitCost(PrdWorkOrder order) {
        List<PrdWorkOrderLine> lines = prdWorkOrderLineMapper.selectList(
                new LambdaQueryWrapper<PrdWorkOrderLine>()
                        .eq(PrdWorkOrderLine::getWorkOrderId, order.getId()));
        if (lines.isEmpty() || order.getPlanQty() == null || order.getPlanQty().compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }

        PrdMaterialIssue latestIssue = prdMaterialIssueMapper.selectOne(
                new LambdaQueryWrapper<PrdMaterialIssue>()
                        .eq(PrdMaterialIssue::getWorkOrderId, order.getId())
                        .eq(PrdMaterialIssue::getStatus, ISSUE_STATUS_ISSUED)
                        .orderByDesc(PrdMaterialIssue::getCreateTime)
                        .last("LIMIT 1"));
        if (latestIssue == null) {
            return BigDecimal.ZERO;
        }

        String materialIds = lines.stream()
                .map(line -> String.valueOf(line.getMaterialId()))
                .distinct()
                .collect(Collectors.joining(","));
        Result<List<MaterialCostDTO>> result = inventoryClient.listAvgCosts(latestIssue.getWarehouseId(), materialIds);
        Map<Long, BigDecimal> costMap = result == null || result.getData() == null
                ? Map.of()
                : result.getData().stream().collect(Collectors.toMap(
                        MaterialCostDTO::getMaterialId,
                        dto -> dto.getAvgCost() == null ? BigDecimal.ZERO : dto.getAvgCost(),
                        (a, b) -> a));

        BigDecimal materialCost = BigDecimal.ZERO;
        for (PrdWorkOrderLine line : lines) {
            materialCost = materialCost.add(
                    line.getRequireQty().multiply(costMap.getOrDefault(line.getMaterialId(), BigDecimal.ZERO)));
        }
        return materialCost.divide(order.getPlanQty(), 4, RoundingMode.HALF_UP);
    }

    /**
     * 批量查询工单，转成 id → 工单 的映射。
     */
    private Map<Long, PrdWorkOrder> loadWorkOrderMap(List<Long> workOrderIds) {
        if (workOrderIds.isEmpty()) {
            return Map.of();
        }
        return prdWorkOrderMapper.selectBatchIds(workOrderIds).stream()
                .collect(Collectors.toMap(PrdWorkOrder::getId, Function.identity(), (a, b) -> a));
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
     * 完工单实体转 VO：产出物料取自来源工单，物料与仓库信息由 Feign 映射补齐。
     */
    private CompletionVO toVO(PrdCompletion completion, PrdWorkOrder workOrder,
                              Map<Long, MaterialOptionDTO> materialMap,
                              Map<Long, WarehouseDTO> warehouseMap) {
        CompletionVO vo = new CompletionVO();
        vo.setId(completion.getId());
        vo.setCompletionNo(completion.getCompletionNo());
        vo.setWorkOrderId(completion.getWorkOrderId());
        vo.setWarehouseId(completion.getWarehouseId());
        vo.setQty(completion.getQty());
        vo.setUnitCost(completion.getUnitCost());
        vo.setTotalCost(completion.getTotalCost());
        vo.setCompleteDate(completion.getCompleteDate());
        vo.setStatus(completion.getStatus());
        vo.setRemark(completion.getRemark());
        vo.setCreateTime(completion.getCreateTime());

        if (workOrder != null) {
            vo.setWorkOrderNo(workOrder.getWoNo());
            vo.setMaterialId(workOrder.getMaterialId());
            MaterialOptionDTO material = materialMap.get(workOrder.getMaterialId());
            if (material != null) {
                vo.setMaterialCode(material.getMaterialCode());
                vo.setMaterialName(material.getMaterialName());
                vo.setSpec(material.getSpec());
                vo.setUnitName(material.getUnitName());
            }
        }
        WarehouseDTO warehouse = warehouseMap.get(completion.getWarehouseId());
        if (warehouse != null) {
            vo.setWarehouseCode(warehouse.getWarehouseCode());
            vo.setWarehouseName(warehouse.getWarehouseName());
        }
        return vo;
    }
}
