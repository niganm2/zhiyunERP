package com.zhiyun.erp.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.api.client.InventoryClient;
import com.zhiyun.erp.api.client.PlatformClient;
import com.zhiyun.erp.api.dto.LocationOptionDTO;
import com.zhiyun.erp.api.dto.MaterialOptionDTO;
import com.zhiyun.erp.api.dto.StockInboundLineDTO;
import com.zhiyun.erp.api.dto.StockInboundRequest;
import com.zhiyun.erp.api.dto.SupplierDTO;
import com.zhiyun.erp.api.dto.WarehouseDTO;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.trade.dto.PurInboundLineSaveDTO;
import com.zhiyun.erp.trade.dto.PurInboundQuery;
import com.zhiyun.erp.trade.dto.PurInboundSaveDTO;
import com.zhiyun.erp.trade.entity.PurInbound;
import com.zhiyun.erp.trade.entity.PurInboundLine;
import com.zhiyun.erp.trade.entity.PurOrder;
import com.zhiyun.erp.trade.entity.PurOrderLine;
import com.zhiyun.erp.trade.mapper.PurInboundLineMapper;
import com.zhiyun.erp.trade.mapper.PurInboundMapper;
import com.zhiyun.erp.trade.mapper.PurOrderLineMapper;
import com.zhiyun.erp.trade.mapper.PurOrderMapper;
import com.zhiyun.erp.trade.vo.PurInboundLineVO;
import com.zhiyun.erp.trade.vo.PurInboundVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 采购入库单服务：选单生成草稿、草稿维护、审核入库三联动。
 *
 * 状态机：0 草稿 → 1 已入库（终态）；只有草稿可修改、删除、审核。
 * 审核联动：① 回写采购订单行已入库数量并推进订单状态 ② Feign 调库存服务加库存写台账 ③ 入库单置已入库。
 * ①②③ 中任一失败整体回滚；库存服务以「入库单号 + 行号」做幂等，重复过账会被拒绝。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PurInboundService {

    /** 草稿：可编辑、可删除、可审核 */
    private static final int STATUS_DRAFT = 0;

    /** 已入库：终态，不可修改删除 */
    private static final int STATUS_PUTAWAY = 1;

    /** 采购订单：已审核，可开始入库 */
    private static final int ORDER_STATUS_AUDITED = 1;

    /** 采购订单：部分入库，可继续入库 */
    private static final int ORDER_STATUS_PARTIAL = 2;

    /** 采购订单：已完成，全部到货，终态 */
    private static final int ORDER_STATUS_COMPLETED = 3;

    /** 库存业务类型：采购入库，与库存服务约定一致 */
    private static final int BIZ_TYPE_PUR_INBOUND = 1;

    /** 库存操作人标识：当前阶段未接入登录，统一记 system */
    private static final String STOCK_OPERATOR = "system";

    /** 当前阶段未接入登录，创建人 / 更新人固定为 0 */
    private static final Long CURRENT_USER_ID = 0L;

    private final PurInboundMapper purInboundMapper;
    private final PurInboundLineMapper purInboundLineMapper;
    private final PurOrderMapper purOrderMapper;
    private final PurOrderLineMapper purOrderLineMapper;
    private final PlatformClient platformClient;
    private final InventoryClient inventoryClient;
    private final DocNoService docNoService;

    /**
     * 分页查询入库单。
     * 明细行数一次 IN 查询后在内存分组统计，避免 N+1；供应商与仓库名称由 Feign 批量补齐。
     */
    public PageResult<PurInboundVO> page(PurInboundQuery query) {
        Page<PurInbound> page = new Page<>(query.getPageNo(), query.getPageSize());

        LambdaQueryWrapper<PurInbound> wrapper = new LambdaQueryWrapper<PurInbound>()
                // 单号模糊匹配，条件为空时不拼接该条件
                .like(StringUtils.hasText(query.getKeyword()), PurInbound::getInboundNo, query.getKeyword())
                .eq(query.getSupplierId() != null, PurInbound::getSupplierId, query.getSupplierId())
                .eq(query.getWarehouseId() != null, PurInbound::getWarehouseId, query.getWarehouseId())
                .eq(query.getStatus() != null, PurInbound::getStatus, query.getStatus())
                .ge(query.getDateFrom() != null, PurInbound::getInboundDate, query.getDateFrom())
                .le(query.getDateTo() != null, PurInbound::getInboundDate, query.getDateTo())
                // 入库日期倒序，同一天按创建时间倒序，最新单据在最前
                .orderByDesc(PurInbound::getInboundDate)
                .orderByDesc(PurInbound::getCreateTime);

        purInboundMapper.selectPage(page, wrapper);

        List<PurInbound> records = page.getRecords();
        if (records.isEmpty()) {
            return PageResult.of(0, page.getCurrent(), page.getSize(), List.of());
        }

        List<Long> inboundIds = records.stream().map(PurInbound::getId).toList();
        Map<Long, Long> lineCountMap = countLines(inboundIds);
        Map<Long, SupplierDTO> supplierMap = loadSupplierMap();
        Map<Long, WarehouseDTO> warehouseMap = loadWarehouseMap();

        List<PurInboundVO> vos = records.stream()
                .map(inbound -> toVO(inbound, supplierMap, warehouseMap,
                        lineCountMap.getOrDefault(inbound.getId(), 0L)))
                .toList();

        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), vos);
    }

    /**
     * 查询入库单详情：头部 + 明细，供应商 / 仓库 / 物料 / 货位信息由 Feign 补齐。
     */
    public PurInboundVO getDetail(Long id) {
        PurInbound inbound = findById(id);
        List<PurInboundLine> lines = listLines(id);

        Map<Long, SupplierDTO> supplierMap = loadSupplierMap();
        Map<Long, WarehouseDTO> warehouseMap = loadWarehouseMap();
        Map<Long, MaterialOptionDTO> materialMap = loadMaterialMap();
        Map<Long, LocationOptionDTO> locationMap = loadLocationMap(null);

        PurInboundVO vo = toVO(inbound, supplierMap, warehouseMap, (long) lines.size());
        // 编辑草稿时前端需要 sourceOrderId 回显选单，表里只有单号，这里按单号反查
        if (StringUtils.hasText(inbound.getSourceDocNo())) {
            PurOrder sourceOrder = purOrderMapper.selectOne(new LambdaQueryWrapper<PurOrder>()
                    .eq(PurOrder::getOrderNo, inbound.getSourceDocNo()));
            vo.setSourceOrderId(sourceOrder == null ? null : sourceOrder.getId());
        }
        vo.setLines(lines.stream().map(line -> toLineVO(line, materialMap, locationMap)).toList());
        return vo;
    }

    /**
     * 选单生成草稿：从已审核 / 部分入库的采购订单，把每行剩余可入库数量带入，一键生成入库单草稿。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createFromOrder(Long sourceOrderId, Long warehouseId, LocalDate inboundDate) {
        PurOrder order = loadOrderForInbound(sourceOrderId);
        ensureWarehouseEnabled(warehouseId);

        List<PurOrderLine> orderLines = listOrderLines(order.getId());
        // 只带入还有剩余可入库数量的行，已全部到货的行不再生成明细
        List<PurOrderLine> pendingLines = orderLines.stream()
                .filter(line -> remainingQty(line).compareTo(BigDecimal.ZERO) > 0)
                .toList();
        if (pendingLines.isEmpty()) {
            throw new BusinessException(ResultCode.CONFLICT, "采购订单已全部入库，无需生成入库单");
        }

        PurInbound inbound = new PurInbound();
        inbound.setInboundNo(docNoService.nextInboundNo());
        inbound.setSourceDocNo(order.getOrderNo());
        inbound.setSupplierId(order.getSupplierId());
        inbound.setWarehouseId(warehouseId);
        inbound.setInboundDate(inboundDate == null ? LocalDate.now() : inboundDate);
        inbound.setStatus(STATUS_DRAFT);
        inbound.setRemark("");
        inbound.setCreateBy(CURRENT_USER_ID);
        inbound.setUpdateBy(CURRENT_USER_ID);

        BigDecimal totalQty = BigDecimal.ZERO;
        BigDecimal totalAmount = BigDecimal.ZERO;
        // 先算合计再插头，明细行金额与合计保持同一口径
        for (PurOrderLine orderLine : pendingLines) {
            BigDecimal qty = remainingQty(orderLine);
            BigDecimal price = orderLine.getPrice();
            totalQty = totalQty.add(qty);
            totalAmount = totalAmount.add(calcAmount(qty, price));
        }
        inbound.setTotalQty(totalQty.setScale(4, RoundingMode.HALF_UP));
        inbound.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
        purInboundMapper.insert(inbound);

        int lineNo = 1;
        for (PurOrderLine orderLine : pendingLines) {
            PurInboundLine line = new PurInboundLine();
            line.setInboundId(inbound.getId());
            line.setMaterialId(orderLine.getMaterialId());
            line.setQty(remainingQty(orderLine));
            line.setPrice(orderLine.getPrice());
            line.setSourceLineId(orderLine.getId());
            // 货位由用户在草稿中补充，生成时默认不指定
            line.setLocationId(0L);
            line.setLineNo(lineNo++);
            // 行金额按实际入库数量重算，不能用订单整行金额
            line.setAmount(calcAmount(line.getQty(), line.getPrice()));
            purInboundLineMapper.insert(line);
        }

        return inbound.getId();
    }

    /**
     * 新增入库单草稿：供应商、来源单号由后端按采购订单补齐，合计由后端按明细汇总。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(PurInboundSaveDTO dto) {
        PurOrder order = loadOrderForInbound(dto.getSourceOrderId());
        ensureWarehouseEnabled(dto.getWarehouseId());
        validateLines(dto.getLines(), loadOrderLineMap(order.getId()), dto.getWarehouseId());

        PurInbound inbound = new PurInbound();
        inbound.setInboundNo(docNoService.nextInboundNo());
        inbound.setSourceDocNo(order.getOrderNo());
        inbound.setSupplierId(order.getSupplierId());
        inbound.setWarehouseId(dto.getWarehouseId());
        inbound.setInboundDate(dto.getInboundDate());
        inbound.setStatus(STATUS_DRAFT);
        // 数据库该列 NOT NULL 默认空串，显式置空避免插入 null
        inbound.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        inbound.setCreateBy(CURRENT_USER_ID);
        inbound.setUpdateBy(CURRENT_USER_ID);
        fillTotals(inbound, dto.getLines());

        purInboundMapper.insert(inbound);
        insertLines(inbound.getId(), dto.getLines());

        return inbound.getId();
    }

    /**
     * 修改入库单：只有草稿可改，明细全量替换。
     * 条件里带 status=0，防止「编辑时单据刚被审核」造成的并发覆盖。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(PurInboundSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "入库单 ID 不能为空");
        }
        PurInbound inbound = findById(dto.getId());
        if (inbound.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以修改");
        }

        PurOrder order = loadOrderForInbound(dto.getSourceOrderId());
        ensureWarehouseEnabled(dto.getWarehouseId());
        validateLines(dto.getLines(), loadOrderLineMap(order.getId()), dto.getWarehouseId());

        PurInbound header = new PurInbound();
        fillTotals(header, dto.getLines());

        // 用 UpdateWrapper 显式 set，保证来源单据、仓库等字段能完整覆盖
        int rows = purInboundMapper.update(null, new LambdaUpdateWrapper<PurInbound>()
                .eq(PurInbound::getId, dto.getId())
                .eq(PurInbound::getStatus, STATUS_DRAFT)
                .set(PurInbound::getSourceDocNo, order.getOrderNo())
                .set(PurInbound::getSupplierId, order.getSupplierId())
                .set(PurInbound::getWarehouseId, dto.getWarehouseId())
                .set(PurInbound::getInboundDate, dto.getInboundDate())
                .set(PurInbound::getRemark, dto.getRemark() == null ? "" : dto.getRemark())
                .set(PurInbound::getTotalQty, header.getTotalQty())
                .set(PurInbound::getTotalAmount, header.getTotalAmount())
                .set(PurInbound::getUpdateBy, CURRENT_USER_ID));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "入库单状态已变化，请刷新后重试");
        }

        // 明细全量替换：先删旧行再插新行，避免逐行 diff 的复杂度
        purInboundLineMapper.delete(new LambdaQueryWrapper<PurInboundLine>()
                .eq(PurInboundLine::getInboundId, dto.getId()));
        insertLines(dto.getId(), dto.getLines());
    }

    /**
     * 删除入库单：只有草稿可删。
     * 主表走 @TableLogic 逻辑删除留痕，明细表无 deleted 列，直接物理删除。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        PurInbound inbound = findById(id);
        if (inbound.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以删除");
        }

        purInboundMapper.deleteById(id);
        purInboundLineMapper.delete(new LambdaQueryWrapper<PurInboundLine>()
                .eq(PurInboundLine::getInboundId, id));
    }

    /**
     * 审核入库（三联动）：
     * ① 逐行回写采购订单已入库数量（条件更新保证累计不超订单数量，防并发超收）；
     * ② 重新统计订单到货情况，推进订单状态为部分入库 / 已完成；
     * ③ Feign 调库存服务加库存写台账，成功后入库单置已入库终态。
     */
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id) {
        PurInbound inbound = findById(id);
        if (inbound.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以审核入库");
        }

        List<PurInboundLine> lines = listLines(id);
        if (lines.isEmpty()) {
            throw new BusinessException(ResultCode.CONFLICT, "入库单没有明细，不能审核");
        }

        PurOrder order = purOrderMapper.selectOne(new LambdaQueryWrapper<PurOrder>()
                .eq(PurOrder::getOrderNo, inbound.getSourceDocNo()));
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "来源采购订单不存在：" + inbound.getSourceDocNo());
        }
        Map<Long, PurOrderLine> orderLineMap = loadOrderLineMap(order.getId());

        // ① 回写已入库数量：条件里带 received_qty + 本次数量 <= qty，保证并发下也不会超收
        for (PurInboundLine line : lines) {
            PurOrderLine orderLine = orderLineMap.get(line.getSourceLineId());
            if (orderLine == null) {
                throw new BusinessException(ResultCode.CONFLICT,
                        "第 " + line.getLineNo() + " 行来源采购订单行不存在");
            }
            BigDecimal remaining = remainingQty(orderLine);
            if (line.getQty().compareTo(remaining) > 0) {
                throw new BusinessException(ResultCode.CONFLICT,
                        "第 " + line.getLineNo() + " 行入库数量超过订单剩余可入库数量（剩余 " + remaining + "）");
            }

            int rows = purOrderLineMapper.update(null, new LambdaUpdateWrapper<PurOrderLine>()
                    .eq(PurOrderLine::getId, line.getSourceLineId())
                    .apply("received_qty + {0} <= qty", line.getQty())
                    .setSql("received_qty = received_qty + " + line.getQty().toPlainString()));
            if (rows == 0) {
                throw new BusinessException(ResultCode.CONFLICT,
                        "第 " + line.getLineNo() + " 行订单已入库数量已变化，请刷新后重试");
            }
        }

        // ② 按最新已入库数量推进订单状态：全部到货 → 已完成，否则 → 部分入库
        refreshOrderStatus(order.getId());

        // ③ 调库存服务过账：加库存 + 写台账，幂等键为入库单号 + 行号
        pushStockInbound(inbound, lines);

        // 入库单 0 → 1，条件更新防并发重复审核
        int rows = purInboundMapper.update(null, new LambdaUpdateWrapper<PurInbound>()
                .eq(PurInbound::getId, id)
                .eq(PurInbound::getStatus, STATUS_DRAFT)
                .set(PurInbound::getStatus, STATUS_PUTAWAY)
                .set(PurInbound::getUpdateBy, CURRENT_USER_ID));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "入库单状态已变化，请刷新后重试");
        }

        log.info("采购入库审核完成，入库单={}，来源订单={}，行数={}",
                inbound.getInboundNo(), inbound.getSourceDocNo(), lines.size());
    }

    /**
     * 按订单所有明细的到货情况推进订单状态：
     * 每行 received_qty >= qty → 已完成；存在到货但未全部到货 → 部分入库。
     * 条件更新限定源状态为 1 / 2，避免与关闭、已完成等终态冲突。
     */
    private void refreshOrderStatus(Long orderId) {
        List<PurOrderLine> orderLines = listOrderLines(orderId);
        boolean allReceived = orderLines.stream()
                .allMatch(line -> line.getReceivedQty().compareTo(line.getQty()) >= 0);
        boolean anyReceived = orderLines.stream()
                .anyMatch(line -> line.getReceivedQty().compareTo(BigDecimal.ZERO) > 0);

        int newStatus = allReceived ? ORDER_STATUS_COMPLETED : ORDER_STATUS_PARTIAL;
        if (!anyReceived) {
            // 理论上审核至少回写一行，这里兜底保持已审核状态
            newStatus = ORDER_STATUS_AUDITED;
        }

        int rows = purOrderMapper.update(null, new LambdaUpdateWrapper<PurOrder>()
                .eq(PurOrder::getId, orderId)
                .in(PurOrder::getStatus, ORDER_STATUS_AUDITED, ORDER_STATUS_PARTIAL)
                .set(PurOrder::getStatus, newStatus)
                .set(PurOrder::getUpdateBy, CURRENT_USER_ID));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "采购订单状态已变化，请刷新后重试");
        }
    }

    /**
     * 调用库存服务入库过账。
     * 交易服务的业务异常以 HTTP 200 + code 返回，因此必须显式判断 code 而不是只看调用是否抛异常。
     */
    private void pushStockInbound(PurInbound inbound, List<PurInboundLine> lines) {
        StockInboundRequest request = new StockInboundRequest();
        request.setBizType(BIZ_TYPE_PUR_INBOUND);
        request.setBizDocNo(inbound.getInboundNo());
        request.setOperator(STOCK_OPERATOR);

        List<StockInboundLineDTO> stockLines = lines.stream().map(line -> {
            StockInboundLineDTO dto = new StockInboundLineDTO();
            // 行号直接沿用入库单行号，与台账唯一键一一对应
            dto.setLineNo(line.getLineNo());
            dto.setMaterialId(line.getMaterialId());
            // 仓库取单据头，货位取单据行
            dto.setWarehouseId(inbound.getWarehouseId());
            dto.setLocationId(line.getLocationId() == null ? 0L : line.getLocationId());
            dto.setQty(line.getQty());
            // 入库单价即订单行单价（未税），用于移动加权平均成本
            dto.setUnitCost(line.getPrice());
            return dto;
        }).toList();
        request.setLines(stockLines);

        Result<Void> result = inventoryClient.inbound(request);
        if (result == null || result.getCode() != ResultCode.SUCCESS.getCode()) {
            String message = result == null ? "库存服务无响应" : result.getMessage();
            throw new BusinessException(ResultCode.ERROR, "库存入库过账失败：" + message);
        }
    }

    /**
     * 加载来源采购订单并校验状态：只有已审核 / 部分入库的订单允许生成入库单。
     */
    private PurOrder loadOrderForInbound(Long sourceOrderId) {
        PurOrder order = purOrderMapper.selectById(sourceOrderId);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "来源采购订单不存在");
        }
        if (order.getStatus() != ORDER_STATUS_AUDITED && order.getStatus() != ORDER_STATUS_PARTIAL) {
            throw new BusinessException(ResultCode.CONFLICT, "只有已审核或部分入库的采购订单可以生成入库单");
        }
        return order;
    }

    /**
     * 校验收货仓库存在且启用。
     */
    private void ensureWarehouseEnabled(Long warehouseId) {
        if (!loadWarehouseMap().containsKey(warehouseId)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "仓库不存在或已停用");
        }
    }

    /**
     * 明细校验：来源行必须属于该订单、物料与来源行一致、同一来源行不能重复、累计入库不超剩余数量；
     * 指定货位时还必须存在且属于本单仓库。
     */
    private void validateLines(List<PurInboundLineSaveDTO> lines,
                               Map<Long, PurOrderLine> orderLineMap, Long warehouseId) {
        Set<Long> sourceLineIds = new HashSet<>();
        for (PurInboundLineSaveDTO line : lines) {
            if (!sourceLineIds.add(line.getSourceLineId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "明细中存在重复的来源采购订单行");
            }

            PurOrderLine orderLine = orderLineMap.get(line.getSourceLineId());
            if (orderLine == null) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "来源采购订单行不存在：" + line.getSourceLineId());
            }
            if (!orderLine.getMaterialId().equals(line.getMaterialId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "物料与来源采购订单行不一致：" + line.getSourceLineId());
            }

            BigDecimal remaining = remainingQty(orderLine);
            if (line.getQty().compareTo(remaining) > 0) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "入库数量超过订单剩余可入库数量，来源行 " + line.getSourceLineId()
                                + " 剩余 " + remaining);
            }
        }

        validateLocations(lines, warehouseId);
    }

    /**
     * 货位校验：只校验显式指定（>0）的货位，未指定货位不参与校验。
     */
    private void validateLocations(List<PurInboundLineSaveDTO> lines, Long warehouseId) {
        List<Long> locationIds = lines.stream()
                .map(PurInboundLineSaveDTO::getLocationId)
                .filter(id -> id != null && id > 0)
                .toList();
        if (locationIds.isEmpty()) {
            return;
        }

        Map<Long, LocationOptionDTO> locationMap = loadLocationMap(null);
        for (Long locationId : locationIds) {
            LocationOptionDTO location = locationMap.get(locationId);
            if (location == null) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "货位不存在或已停用：" + locationId);
            }
            if (!warehouseId.equals(location.getWarehouseId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "货位不属于当前收货仓库：" + locationId);
            }
        }
    }

    /**
     * 计算剩余可入库数量 = 订单数量 - 已入库数量。
     */
    private BigDecimal remainingQty(PurOrderLine orderLine) {
        BigDecimal received = orderLine.getReceivedQty() == null ? BigDecimal.ZERO : orderLine.getReceivedQty();
        return orderLine.getQty().subtract(received);
    }

    /**
     * 行金额 = 数量 × 单价，保留 2 位小数；金额只由后端计算，前端传什么金额都不采信。
     */
    private BigDecimal calcAmount(BigDecimal qty, BigDecimal price) {
        return qty.multiply(price).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 汇总合计：合计数量保留 4 位，合计金额保留 2 位。
     */
    private void fillTotals(PurInbound inbound, List<PurInboundLineSaveDTO> lines) {
        BigDecimal totalQty = BigDecimal.ZERO;
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (PurInboundLineSaveDTO line : lines) {
            totalQty = totalQty.add(line.getQty());
            totalAmount = totalAmount.add(calcAmount(line.getQty(), line.getPrice()));
        }
        inbound.setTotalQty(totalQty.setScale(4, RoundingMode.HALF_UP));
        inbound.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
    }

    /**
     * 批量插入明细：行号按提交顺序从 1 递增，货位未指定时落 0。
     */
    private void insertLines(Long inboundId, List<PurInboundLineSaveDTO> lines) {
        int lineNo = 1;
        for (PurInboundLineSaveDTO dto : lines) {
            PurInboundLine line = new PurInboundLine();
            line.setInboundId(inboundId);
            line.setMaterialId(dto.getMaterialId());
            line.setQty(dto.getQty());
            line.setPrice(dto.getPrice());
            line.setAmount(calcAmount(dto.getQty(), dto.getPrice()));
            line.setSourceLineId(dto.getSourceLineId());
            line.setLocationId(dto.getLocationId() == null ? 0L : dto.getLocationId());
            line.setLineNo(lineNo++);
            purInboundLineMapper.insert(line);
        }
    }

    /**
     * 按 ID 查入库单，不存在直接抛 404。
     */
    private PurInbound findById(Long id) {
        PurInbound inbound = purInboundMapper.selectById(id);
        if (inbound == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "采购入库单不存在");
        }
        return inbound;
    }

    /**
     * 查询入库单明细，按行号升序。
     */
    private List<PurInboundLine> listLines(Long inboundId) {
        return purInboundLineMapper.selectList(new LambdaQueryWrapper<PurInboundLine>()
                .eq(PurInboundLine::getInboundId, inboundId)
                .orderByAsc(PurInboundLine::getLineNo));
    }

    /**
     * 查询采购订单明细，按行号升序。
     */
    private List<PurOrderLine> listOrderLines(Long orderId) {
        return purOrderLineMapper.selectList(new LambdaQueryWrapper<PurOrderLine>()
                .eq(PurOrderLine::getOrderId, orderId)
                .orderByAsc(PurOrderLine::getLineNo));
    }

    /**
     * 采购订单明细转 id → 实体 的映射，便于按来源行号校验。
     */
    private Map<Long, PurOrderLine> loadOrderLineMap(Long orderId) {
        return listOrderLines(orderId).stream()
                .collect(Collectors.toMap(PurOrderLine::getId, Function.identity(), (a, b) -> a));
    }

    /**
     * 按当前页入库单 ID 批量统计明细行数，一次查询后在内存分组，避免逐单 count 造成 N+1。
     */
    private Map<Long, Long> countLines(List<Long> inboundIds) {
        List<PurInboundLine> lines = purInboundLineMapper.selectList(new LambdaQueryWrapper<PurInboundLine>()
                // 只取 inbound_id 一列，减少网络与内存开销
                .select(PurInboundLine::getInboundId)
                .in(PurInboundLine::getInboundId, inboundIds));
        return lines.stream().collect(Collectors.groupingBy(PurInboundLine::getInboundId, Collectors.counting()));
    }

    /**
     * 拉取启用供应商，转成 id → DTO 的映射。
     */
    private Map<Long, SupplierDTO> loadSupplierMap() {
        Result<List<SupplierDTO>> result = platformClient.listSupplierOptions();
        if (result == null || result.getData() == null) {
            return Map.of();
        }
        return result.getData().stream()
                .collect(Collectors.toMap(SupplierDTO::getId, Function.identity(), (a, b) -> a));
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
     * 拉取启用货位，转成 id → DTO 的映射；warehouseId 为空则拉全部启用货位。
     */
    private Map<Long, LocationOptionDTO> loadLocationMap(Long warehouseId) {
        Result<List<LocationOptionDTO>> result = platformClient.listLocationOptions(warehouseId);
        if (result == null || result.getData() == null) {
            return Map.of();
        }
        return result.getData().stream()
                .collect(Collectors.toMap(LocationOptionDTO::getId, Function.identity(), (a, b) -> a));
    }

    /**
     * 主表实体转 VO，并用供应商 / 仓库映射补齐编码与名称。
     */
    private PurInboundVO toVO(PurInbound inbound, Map<Long, SupplierDTO> supplierMap,
                              Map<Long, WarehouseDTO> warehouseMap, long lineCount) {
        PurInboundVO vo = new PurInboundVO();
        vo.setId(inbound.getId());
        vo.setInboundNo(inbound.getInboundNo());
        vo.setSourceDocNo(inbound.getSourceDocNo());
        vo.setSupplierId(inbound.getSupplierId());
        vo.setWarehouseId(inbound.getWarehouseId());
        vo.setInboundDate(inbound.getInboundDate());
        vo.setTotalQty(inbound.getTotalQty());
        vo.setTotalAmount(inbound.getTotalAmount());
        vo.setStatus(inbound.getStatus());
        vo.setRemark(inbound.getRemark());
        vo.setCreateTime(inbound.getCreateTime());
        vo.setLineCount((int) lineCount);

        SupplierDTO supplier = supplierMap.get(inbound.getSupplierId());
        if (supplier != null) {
            vo.setSupplierCode(supplier.getSupplierCode());
            vo.setSupplierName(supplier.getSupplierName());
        }
        WarehouseDTO warehouse = warehouseMap.get(inbound.getWarehouseId());
        if (warehouse != null) {
            vo.setWarehouseCode(warehouse.getWarehouseCode());
            vo.setWarehouseName(warehouse.getWarehouseName());
        }
        return vo;
    }

    /**
     * 明细实体转 VO，并用物料 / 货位映射补齐编码、名称、规格、单位。
     */
    private PurInboundLineVO toLineVO(PurInboundLine line, Map<Long, MaterialOptionDTO> materialMap,
                                      Map<Long, LocationOptionDTO> locationMap) {
        PurInboundLineVO vo = new PurInboundLineVO();
        vo.setId(line.getId());
        vo.setInboundId(line.getInboundId());
        vo.setMaterialId(line.getMaterialId());
        vo.setQty(line.getQty());
        vo.setPrice(line.getPrice());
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
