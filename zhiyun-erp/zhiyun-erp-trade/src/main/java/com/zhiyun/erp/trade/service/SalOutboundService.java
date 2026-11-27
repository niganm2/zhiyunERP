package com.zhiyun.erp.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.api.client.InventoryClient;
import com.zhiyun.erp.api.client.PlatformClient;
import com.zhiyun.erp.api.dto.CustomerDTO;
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
import com.zhiyun.erp.trade.dto.SalOutboundLineSaveDTO;
import com.zhiyun.erp.trade.dto.SalOutboundQuery;
import com.zhiyun.erp.trade.dto.SalOutboundSaveDTO;
import com.zhiyun.erp.trade.entity.SalOrder;
import com.zhiyun.erp.trade.entity.SalOrderLine;
import com.zhiyun.erp.trade.entity.SalOutbound;
import com.zhiyun.erp.trade.entity.SalOutboundLine;
import com.zhiyun.erp.trade.mapper.SalOrderLineMapper;
import com.zhiyun.erp.trade.mapper.SalOrderMapper;
import com.zhiyun.erp.trade.mapper.SalOutboundLineMapper;
import com.zhiyun.erp.trade.mapper.SalOutboundMapper;
import com.zhiyun.erp.trade.vo.SalOutboundLineVO;
import com.zhiyun.erp.trade.vo.SalOutboundVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 销售出库服务：选单生成、草稿维护、审核出库三联动。
 *
 * 审核三联动：
 * ① 本地事务回写销售订单行已出库数量（条件更新不超发）并推进订单状态 1→2→3；
 * ② Feign 调库存服务出库扣减并写台账，拿回每行出库成本回写 cost_price；
 * ③ 出库单 0→1 终态（条件更新防重复审核）。
 * 已知边界：Feign 成功但本地事务失败的极端情况会库存已扣、单据未审，
 * 后续用 msg_outbox 做最终一致补偿（项目已预留该表）。
 */
@Service
@RequiredArgsConstructor
public class SalOutboundService {

    /** 出库单状态：草稿 */
    private static final int STATUS_DRAFT = 0;

    /** 出库单状态：已出库（终态） */
    private static final int STATUS_OUTBOUND = 1;

    /** 销售订单状态：已审核 */
    private static final int ORDER_STATUS_AUDITED = 1;

    /** 销售订单状态：部分出库 */
    private static final int ORDER_STATUS_PARTIAL = 2;

    /** 销售订单状态：已完成 */
    private static final int ORDER_STATUS_COMPLETED = 3;

    /** 库存业务类型：销售出库 */
    private static final int STOCK_BIZ_TYPE = 2;

    /** 库存预占业务类型：销售订单（出库核销对象） */
    private static final int RESERVE_BIZ_TYPE = 1;

    /** 当前阶段未接入登录，创建人 / 更新人固定为 0，操作人标识固定 system */
    private static final Long CURRENT_USER_ID = 0L;
    private static final String OPERATOR = "system";

    private final SalOutboundMapper salOutboundMapper;
    private final SalOutboundLineMapper salOutboundLineMapper;
    private final SalOrderMapper salOrderMapper;
    private final SalOrderLineMapper salOrderLineMapper;
    private final PlatformClient platformClient;
    private final InventoryClient inventoryClient;
    private final DocNoService docNoService;

    /**
     * 分页查询出库单：行数批量统计，客户 / 仓库名称 Feign 补齐。
     */
    public PageResult<SalOutboundVO> page(SalOutboundQuery query) {
        Page<SalOutbound> page = new Page<>(query.getPageNo(), query.getPageSize());

        LambdaQueryWrapper<SalOutbound> wrapper = new LambdaQueryWrapper<SalOutbound>()
                .like(StringUtils.hasText(query.getKeyword()), SalOutbound::getOutboundNo, query.getKeyword())
                .eq(query.getCustomerId() != null, SalOutbound::getCustomerId, query.getCustomerId())
                .eq(query.getWarehouseId() != null, SalOutbound::getWarehouseId, query.getWarehouseId())
                .eq(query.getStatus() != null, SalOutbound::getStatus, query.getStatus())
                .ge(query.getDateFrom() != null, SalOutbound::getOutboundDate, query.getDateFrom())
                .le(query.getDateTo() != null, SalOutbound::getOutboundDate, query.getDateTo())
                .orderByDesc(SalOutbound::getOutboundDate)
                .orderByDesc(SalOutbound::getCreateTime);

        salOutboundMapper.selectPage(page, wrapper);

        List<SalOutbound> records = page.getRecords();
        if (records.isEmpty()) {
            return PageResult.of(0, page.getCurrent(), page.getSize(), List.of());
        }

        List<Long> outboundIds = records.stream().map(SalOutbound::getId).toList();
        Map<Long, Long> lineCountMap = countLines(outboundIds);
        Map<Long, CustomerDTO> customerMap = loadCustomerMap();
        Map<Long, WarehouseDTO> warehouseMap = loadWarehouseMap();

        List<SalOutboundVO> vos = records.stream()
                .map(o -> toVO(o, customerMap, warehouseMap, lineCountMap.getOrDefault(o.getId(), 0L)))
                .toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), vos);
    }

    /**
     * 出库单详情：头部 + 明细；来源订单 ID 按来源单号反查回填，供前端编辑草稿时选单回显。
     */
    public SalOutboundVO getDetail(Long id) {
        SalOutbound outbound = salOutboundMapper.selectById(id);
        if (outbound == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "出库单不存在");
        }

        List<SalOutboundLine> lines = salOutboundLineMapper.selectList(new LambdaQueryWrapper<SalOutboundLine>()
                .eq(SalOutboundLine::getOutboundId, id)
                .orderByAsc(SalOutboundLine::getLineNo));

        SalOutboundVO vo = toVO(outbound, loadCustomerMap(), loadWarehouseMap(), lines.size());

        // 来源订单号反查订单 ID（出库单只存单号），找不到时保持 null
        if (StringUtils.hasText(outbound.getSourceDocNo())) {
            SalOrder source = salOrderMapper.selectOne(new LambdaQueryWrapper<SalOrder>()
                    .eq(SalOrder::getOrderNo, outbound.getSourceDocNo()));
            if (source != null) {
                vo.setSourceOrderId(source.getId());
            }
        }

        Map<Long, MaterialOptionDTO> materialMap = loadMaterialMap();
        Map<Long, LocationOptionDTO> locationMap = loadLocationMap();
        vo.setLines(lines.stream().map(line -> toLineVO(line, materialMap, locationMap)).toList());
        return vo;
    }

    /**
     * 选单生成出库草稿：从已审核 / 部分出库的销售订单带出剩余可出库明细。
     * 数量默认 = 订单数量 - 已出库数量；已全部出库的订单直接拒绝。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createFromOrder(Long orderId, Long warehouseId) {
        SalOrder order = salOrderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "销售订单不存在");
        }
        if (order.getStatus() != ORDER_STATUS_AUDITED && order.getStatus() != ORDER_STATUS_PARTIAL) {
            throw new BusinessException(ResultCode.CONFLICT, "只有已审核或部分出库的订单可以生成出库单");
        }
        validateWarehouse(warehouseId);

        List<SalOrderLine> orderLines = salOrderLineMapper.selectList(new LambdaQueryWrapper<SalOrderLine>()
                .eq(SalOrderLine::getOrderId, orderId)
                .orderByAsc(SalOrderLine::getLineNo));

        List<SalOrderLine> remaining = orderLines.stream()
                .filter(l -> l.getQty().subtract(l.getShippedQty()).compareTo(BigDecimal.ZERO) > 0)
                .toList();
        if (remaining.isEmpty()) {
            throw new BusinessException(ResultCode.CONFLICT, "订单 " + order.getOrderNo() + " 已全部出库");
        }

        SalOutbound outbound = new SalOutbound();
        outbound.setOutboundNo(docNoService.nextOutboundNo());
        outbound.setSourceDocNo(order.getOrderNo());
        outbound.setCustomerId(order.getCustomerId());
        outbound.setWarehouseId(warehouseId);
        outbound.setOutboundDate(LocalDate.now());
        outbound.setStatus(STATUS_DRAFT);
        outbound.setRemark("");
        outbound.setCreateBy(CURRENT_USER_ID);
        outbound.setUpdateBy(CURRENT_USER_ID);

        BigDecimal totalQty = BigDecimal.ZERO;
        BigDecimal totalAmount = BigDecimal.ZERO;
        int lineNo = 1;
        List<SalOutboundLine> lines = new java.util.ArrayList<>();
        for (SalOrderLine ol : remaining) {
            BigDecimal qty = ol.getQty().subtract(ol.getShippedQty());
            SalOutboundLine line = new SalOutboundLine();
            line.setMaterialId(ol.getMaterialId());
            line.setQty(qty);
            line.setPrice(ol.getPrice());
            line.setCostPrice(BigDecimal.ZERO);
            line.setAmount(qty.multiply(ol.getPrice()).setScale(2, RoundingMode.HALF_UP));
            line.setSourceLineId(ol.getId());
            line.setLocationId(0L);
            line.setLineNo(lineNo++);
            lines.add(line);
            totalQty = totalQty.add(qty);
            totalAmount = totalAmount.add(line.getAmount());
        }
        outbound.setTotalQty(totalQty.setScale(4, RoundingMode.HALF_UP));
        outbound.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
        outbound.setTotalCost(BigDecimal.ZERO);

        salOutboundMapper.insert(outbound);
        for (SalOutboundLine line : lines) {
            line.setOutboundId(outbound.getId());
            salOutboundLineMapper.insert(line);
        }
        return outbound.getId();
    }

    /**
     * 新增出库草稿：校验来源订单、明细归属与剩余可出库数量。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(SalOutboundSaveDTO dto) {
        SalOrder order = loadAndCheckSourceOrder(dto.getSourceOrderId());
        validateWarehouse(dto.getWarehouseId());
        Map<Long, SalOrderLine> orderLineMap = loadOrderLineMap(order.getId());
        validateLines(dto.getLines(), orderLineMap, dto.getWarehouseId());

        SalOutbound outbound = new SalOutbound();
        outbound.setOutboundNo(docNoService.nextOutboundNo());
        outbound.setSourceDocNo(order.getOrderNo());
        outbound.setCustomerId(order.getCustomerId());
        outbound.setWarehouseId(dto.getWarehouseId());
        outbound.setOutboundDate(dto.getOutboundDate());
        outbound.setStatus(STATUS_DRAFT);
        outbound.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        outbound.setCreateBy(CURRENT_USER_ID);
        outbound.setUpdateBy(CURRENT_USER_ID);
        outbound.setTotalCost(BigDecimal.ZERO);
        fillTotals(outbound, dto.getLines());

        salOutboundMapper.insert(outbound);
        insertLines(outbound.getId(), dto.getLines());
        return outbound.getId();
    }

    /**
     * 修改出库草稿：只有草稿可改，明细全量替换；条件更新带 status=0 防并发。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(SalOutboundSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "出库单 ID 不能为空");
        }
        SalOutbound outbound = salOutboundMapper.selectById(dto.getId());
        if (outbound == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "出库单不存在");
        }
        if (outbound.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以修改");
        }

        SalOrder order = loadAndCheckSourceOrder(dto.getSourceOrderId());
        validateWarehouse(dto.getWarehouseId());
        Map<Long, SalOrderLine> orderLineMap = loadOrderLineMap(order.getId());
        validateLines(dto.getLines(), orderLineMap, dto.getWarehouseId());

        SalOutbound header = new SalOutbound();
        fillTotals(header, dto.getLines());
        int rows = salOutboundMapper.update(null, new LambdaUpdateWrapper<SalOutbound>()
                .eq(SalOutbound::getId, dto.getId())
                .eq(SalOutbound::getStatus, STATUS_DRAFT)
                .set(SalOutbound::getSourceDocNo, order.getOrderNo())
                .set(SalOutbound::getCustomerId, order.getCustomerId())
                .set(SalOutbound::getWarehouseId, dto.getWarehouseId())
                .set(SalOutbound::getOutboundDate, dto.getOutboundDate())
                .set(SalOutbound::getRemark, dto.getRemark() == null ? "" : dto.getRemark())
                .set(SalOutbound::getTotalQty, header.getTotalQty())
                .set(SalOutbound::getTotalAmount, header.getTotalAmount())
                .set(SalOutbound::getUpdateBy, CURRENT_USER_ID));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "出库单状态已变化，请刷新后重试");
        }

        salOutboundLineMapper.delete(new LambdaQueryWrapper<SalOutboundLine>()
                .eq(SalOutboundLine::getOutboundId, dto.getId()));
        insertLines(dto.getId(), dto.getLines());
    }

    /**
     * 审核出库：三联动。只有草稿可审核，已出库是终态不可改。
     */
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id) {
        SalOutbound outbound = salOutboundMapper.selectById(id);
        if (outbound == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "出库单不存在");
        }
        if (outbound.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以审核出库");
        }

        List<SalOutboundLine> lines = salOutboundLineMapper.selectList(new LambdaQueryWrapper<SalOutboundLine>()
                .eq(SalOutboundLine::getOutboundId, id)
                .orderByAsc(SalOutboundLine::getLineNo));
        if (lines.isEmpty()) {
            throw new BusinessException(ResultCode.CONFLICT, "出库单没有明细，不能审核");
        }

        // ① 回写订单行已出库数量：条件更新 shipped_qty + 本次数量 <= qty，并发下也不会超发
        SalOrder order = salOrderMapper.selectOne(new LambdaQueryWrapper<SalOrder>()
                .eq(SalOrder::getOrderNo, outbound.getSourceDocNo()));
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "来源销售订单不存在");
        }
        Map<Long, SalOrderLine> orderLineMap = loadOrderLineMap(order.getId());
        for (SalOutboundLine line : lines) {
            SalOrderLine ol = orderLineMap.get(line.getSourceLineId());
            if (ol == null) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "来源订单行不存在：" + line.getSourceLineId());
            }
            int updated = salOrderLineMapper.update(null, new LambdaUpdateWrapper<SalOrderLine>()
                    .eq(SalOrderLine::getId, ol.getId())
                    .apply("shipped_qty + {0} <= qty", line.getQty())
                    .setSql("shipped_qty = shipped_qty + " + line.getQty().toPlainString()));
            if (updated == 0) {
                throw new BusinessException(ResultCode.CONFLICT,
                        "订单行 " + ol.getLineNo() + " 剩余可出库数量不足，请刷新后调整");
            }
        }

        // ② 推进订单状态：全发完 → 3 已完成，否则 → 2 部分出库；条件限定源状态 1/2
        List<SalOrderLine> freshLines = salOrderLineMapper.selectList(new LambdaQueryWrapper<SalOrderLine>()
                .eq(SalOrderLine::getOrderId, order.getId()));
        boolean allShipped = freshLines.stream()
                .allMatch(l -> l.getShippedQty().compareTo(l.getQty()) >= 0);
        int orderStatus = allShipped ? ORDER_STATUS_COMPLETED : ORDER_STATUS_PARTIAL;
        salOrderMapper.update(null, new LambdaUpdateWrapper<SalOrder>()
                .eq(SalOrder::getId, order.getId())
                .in(SalOrder::getStatus, ORDER_STATUS_AUDITED, ORDER_STATUS_PARTIAL)
                .set(SalOrder::getStatus, orderStatus)
                .set(SalOrder::getUpdateBy, CURRENT_USER_ID));

        // ③ Feign 调库存出库：显式判断返回 code（业务异常是 HTTP 200 + code 409）。
        // 同时要求核销来源订单的库存预占：行 refLineNo 传订单行号，
        // 库存服务据此核减仓库级锁定并把预占记录剩余量递减。
        StockOutboundRequest request = new StockOutboundRequest();
        request.setBizType(STOCK_BIZ_TYPE);
        request.setBizDocNo(outbound.getOutboundNo());
        request.setOperator(OPERATOR);
        request.setReleaseBizType(RESERVE_BIZ_TYPE);
        request.setReleaseBizDocNo(outbound.getSourceDocNo());
        request.setLines(lines.stream().map(line -> {
            SalOrderLine ol = orderLineMap.get(line.getSourceLineId());
            StockOutboundLineDTO l = new StockOutboundLineDTO();
            l.setLineNo(line.getLineNo());
            l.setMaterialId(line.getMaterialId());
            l.setWarehouseId(outbound.getWarehouseId());
            l.setLocationId(line.getLocationId() == null ? 0L : line.getLocationId());
            l.setQty(line.getQty());
            l.setRefLineNo(ol == null ? null : ol.getLineNo());
            return l;
        }).toList());

        Result<List<StockOutboundCostDTO>> stockResult = inventoryClient.outbound(request);
        if (stockResult == null || stockResult.getCode() != 200) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "库存出库失败：" + (stockResult == null ? "库存服务无响应" : stockResult.getMessage()));
        }

        // ④ 回写每行出库成本，汇总 total_cost
        Map<Integer, StockOutboundCostDTO> costMap = stockResult.getData() == null
                ? Map.of()
                : stockResult.getData().stream()
                .collect(Collectors.toMap(StockOutboundCostDTO::getLineNo, Function.identity(), (a, b) -> a));
        BigDecimal totalCost = BigDecimal.ZERO;
        for (SalOutboundLine line : lines) {
            StockOutboundCostDTO cost = costMap.get(line.getLineNo());
            if (cost == null) {
                throw new BusinessException(ResultCode.ERROR,
                        "库存服务未返回第 " + line.getLineNo() + " 行出库成本");
            }
            salOutboundLineMapper.update(null, new LambdaUpdateWrapper<SalOutboundLine>()
                    .eq(SalOutboundLine::getId, line.getId())
                    .set(SalOutboundLine::getCostPrice, cost.getUnitCost()));
            totalCost = totalCost.add(cost.getAmount());
        }

        // ⑤ 出库单 0→1，条件更新防重复审核
        int rows = salOutboundMapper.update(null, new LambdaUpdateWrapper<SalOutbound>()
                .eq(SalOutbound::getId, id)
                .eq(SalOutbound::getStatus, STATUS_DRAFT)
                .set(SalOutbound::getStatus, STATUS_OUTBOUND)
                .set(SalOutbound::getTotalCost, totalCost.setScale(2, RoundingMode.HALF_UP))
                .set(SalOutbound::getUpdateBy, CURRENT_USER_ID));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "出库单状态已变化，请刷新后重试");
        }
    }

    /**
     * 删除出库单：只有草稿可删；主表逻辑删除，明细物理删除。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        SalOutbound outbound = salOutboundMapper.selectById(id);
        if (outbound == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "出库单不存在");
        }
        if (outbound.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以删除");
        }
        salOutboundMapper.deleteById(id);
        salOutboundLineMapper.delete(new LambdaQueryWrapper<SalOutboundLine>()
                .eq(SalOutboundLine::getOutboundId, id));
    }

    /** 加载来源订单并校验状态允许出库 */
    private SalOrder loadAndCheckSourceOrder(Long orderId) {
        SalOrder order = salOrderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "来源销售订单不存在");
        }
        if (order.getStatus() != ORDER_STATUS_AUDITED && order.getStatus() != ORDER_STATUS_PARTIAL) {
            throw new BusinessException(ResultCode.CONFLICT, "来源订单必须是已审核或部分出库状态");
        }
        return order;
    }

    /** 订单行按 ID 建索引 */
    private Map<Long, SalOrderLine> loadOrderLineMap(Long orderId) {
        return salOrderLineMapper.selectList(new LambdaQueryWrapper<SalOrderLine>()
                        .eq(SalOrderLine::getOrderId, orderId))
                .stream()
                .collect(Collectors.toMap(SalOrderLine::getId, Function.identity(), (a, b) -> a));
    }

    /**
     * 明细校验：来源行属于订单、物料一致、同一来源行不重复、数量不超剩余、货位属于仓库。
     */
    private void validateLines(List<SalOutboundLineSaveDTO> lines, Map<Long, SalOrderLine> orderLineMap,
                               Long warehouseId) {
        Set<Long> sourceLineIds = new HashSet<>();
        Map<Long, LocationOptionDTO> locationMap = loadLocationMap();
        for (SalOutboundLineSaveDTO line : lines) {
            SalOrderLine ol = orderLineMap.get(line.getSourceLineId());
            if (ol == null) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "来源订单行不属于该订单：" + line.getSourceLineId());
            }
            if (!ol.getMaterialId().equals(line.getMaterialId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "物料必须与来源订单行一致");
            }
            if (!sourceLineIds.add(line.getSourceLineId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "同一来源订单行不可重复出库");
            }
            BigDecimal remaining = ol.getQty().subtract(ol.getShippedQty());
            if (line.getQty().compareTo(remaining) > 0) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "订单行 " + ol.getLineNo() + " 出库数量超过剩余可出库数量 " + remaining.stripTrailingZeros().toPlainString());
            }
            if (line.getLocationId() != null && line.getLocationId() != 0L) {
                LocationOptionDTO location = locationMap.get(line.getLocationId());
                if (location == null) {
                    throw new BusinessException(ResultCode.BAD_REQUEST, "货位不存在或已停用：" + line.getLocationId());
                }
                if (!warehouseId.equals(location.getWarehouseId())) {
                    throw new BusinessException(ResultCode.BAD_REQUEST, "货位不属于本单发货仓库");
                }
            }
        }
    }

    /** 仓库必须存在且启用 */
    private void validateWarehouse(Long warehouseId) {
        if (!loadWarehouseMap().containsKey(warehouseId)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "发货仓库不存在或已停用");
        }
    }

    /** 合计：数量 4 位、金额 2 位 */
    private void fillTotals(SalOutbound outbound, List<SalOutboundLineSaveDTO> lines) {
        BigDecimal totalQty = BigDecimal.ZERO;
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (SalOutboundLineSaveDTO line : lines) {
            totalQty = totalQty.add(line.getQty());
            totalAmount = totalAmount.add(line.getQty().multiply(line.getPrice()).setScale(2, RoundingMode.HALF_UP));
        }
        outbound.setTotalQty(totalQty.setScale(4, RoundingMode.HALF_UP));
        outbound.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
    }

    /** 批量插入明细：行号从 1 递增，成本价草稿阶段为 0 */
    private void insertLines(Long outboundId, List<SalOutboundLineSaveDTO> lines) {
        int lineNo = 1;
        for (SalOutboundLineSaveDTO dto : lines) {
            SalOutboundLine line = new SalOutboundLine();
            line.setOutboundId(outboundId);
            line.setMaterialId(dto.getMaterialId());
            line.setQty(dto.getQty());
            line.setPrice(dto.getPrice());
            line.setCostPrice(BigDecimal.ZERO);
            line.setAmount(dto.getQty().multiply(dto.getPrice()).setScale(2, RoundingMode.HALF_UP));
            line.setSourceLineId(dto.getSourceLineId());
            line.setLocationId(dto.getLocationId() == null ? 0L : dto.getLocationId());
            line.setLineNo(lineNo++);
            salOutboundLineMapper.insert(line);
        }
    }

    /** 批量统计行数，避免 N+1 */
    private Map<Long, Long> countLines(List<Long> outboundIds) {
        List<SalOutboundLine> lines = salOutboundLineMapper.selectList(new LambdaQueryWrapper<SalOutboundLine>()
                .select(SalOutboundLine::getOutboundId)
                .in(SalOutboundLine::getOutboundId, outboundIds));
        return lines.stream().collect(Collectors.groupingBy(SalOutboundLine::getOutboundId, Collectors.counting()));
    }

    private Map<Long, CustomerDTO> loadCustomerMap() {
        Result<List<CustomerDTO>> result = platformClient.listCustomerOptions();
        if (result == null || result.getData() == null) {
            return Map.of();
        }
        return result.getData().stream()
                .collect(Collectors.toMap(CustomerDTO::getId, Function.identity(), (a, b) -> a));
    }

    private Map<Long, WarehouseDTO> loadWarehouseMap() {
        Result<List<WarehouseDTO>> result = platformClient.listWarehouseOptions();
        if (result == null || result.getData() == null) {
            return Map.of();
        }
        return result.getData().stream()
                .collect(Collectors.toMap(WarehouseDTO::getId, Function.identity(), (a, b) -> a));
    }

    private Map<Long, MaterialOptionDTO> loadMaterialMap() {
        Result<List<MaterialOptionDTO>> result = platformClient.listMaterialOptions();
        if (result == null || result.getData() == null) {
            return Map.of();
        }
        return result.getData().stream()
                .collect(Collectors.toMap(MaterialOptionDTO::getId, Function.identity(), (a, b) -> a));
    }

    private Map<Long, LocationOptionDTO> loadLocationMap() {
        Result<List<LocationOptionDTO>> result = platformClient.listLocationOptions(null);
        if (result == null || result.getData() == null) {
            return Map.of();
        }
        return result.getData().stream()
                .collect(Collectors.toMap(LocationOptionDTO::getId, Function.identity(), (a, b) -> a));
    }

    /** 主表转 VO，补客户与仓库名称 */
    private SalOutboundVO toVO(SalOutbound outbound, Map<Long, CustomerDTO> customerMap,
                               Map<Long, WarehouseDTO> warehouseMap, long lineCount) {
        SalOutboundVO vo = new SalOutboundVO();
        vo.setId(outbound.getId());
        vo.setOutboundNo(outbound.getOutboundNo());
        vo.setSourceDocNo(outbound.getSourceDocNo());
        vo.setCustomerId(outbound.getCustomerId());
        vo.setWarehouseId(outbound.getWarehouseId());
        vo.setOutboundDate(outbound.getOutboundDate());
        vo.setTotalQty(outbound.getTotalQty());
        vo.setTotalAmount(outbound.getTotalAmount());
        vo.setTotalCost(outbound.getTotalCost());
        vo.setStatus(outbound.getStatus());
        vo.setRemark(outbound.getRemark());
        vo.setCreateTime(outbound.getCreateTime());
        vo.setLineCount((int) lineCount);

        CustomerDTO customer = customerMap.get(outbound.getCustomerId());
        if (customer != null) {
            vo.setCustomerCode(customer.getCustomerCode());
            vo.setCustomerName(customer.getCustomerName());
        }
        WarehouseDTO warehouse = warehouseMap.get(outbound.getWarehouseId());
        if (warehouse != null) {
            vo.setWarehouseCode(warehouse.getWarehouseCode());
            vo.setWarehouseName(warehouse.getWarehouseName());
        }
        return vo;
    }

    /** 明细转 VO，补物料与货位名称 */
    private SalOutboundLineVO toLineVO(SalOutboundLine line, Map<Long, MaterialOptionDTO> materialMap,
                                       Map<Long, LocationOptionDTO> locationMap) {
        SalOutboundLineVO vo = new SalOutboundLineVO();
        vo.setId(line.getId());
        vo.setOutboundId(line.getOutboundId());
        vo.setMaterialId(line.getMaterialId());
        vo.setQty(line.getQty());
        vo.setPrice(line.getPrice());
        vo.setCostPrice(line.getCostPrice());
        vo.setAmount(line.getAmount());
        vo.setSourceLineId(line.getSourceLineId());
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
