package com.zhiyun.erp.inventory.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhiyun.erp.api.dto.StockInboundLineDTO;
import com.zhiyun.erp.api.dto.StockInboundRequest;
import com.zhiyun.erp.api.dto.StockOutboundCostDTO;
import com.zhiyun.erp.api.dto.StockOutboundLineDTO;
import com.zhiyun.erp.api.dto.StockOutboundRequest;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.inventory.entity.InvReservation;
import com.zhiyun.erp.inventory.entity.InvStock;
import com.zhiyun.erp.inventory.entity.InvStockTxn;
import com.zhiyun.erp.inventory.mapper.InvReservationMapper;
import com.zhiyun.erp.inventory.mapper.InvStockMapper;
import com.zhiyun.erp.inventory.mapper.InvStockTxnMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 库存服务：库存的唯一写入口。
 * 入库流程 = 加库存余额（乐观锁） + 写库存台账，两者在同一本地事务内提交，任一失败整体回滚。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockService {

    /** 业务类型：采购入库 */
    private static final int BIZ_TYPE_PUR_INBOUND = 1;

    /** 业务类型：销售出库 */
    private static final int BIZ_TYPE_SAL_OUTBOUND = 2;

    /** 业务类型：生产领料出库 */
    private static final int BIZ_TYPE_PRD_ISSUE = 3;

    /** 业务类型：生产完工入库 */
    private static final int BIZ_TYPE_PRD_COMPLETION = 4;

    /** 出入库方向：入库 */
    private static final int DIRECTION_IN = 1;

    /** 出入库方向：出库 */
    private static final int DIRECTION_OUT = 2;

    /** 乐观锁冲突时的最大重试次数，超过即判定并发冲突，让调用方重试整张单据 */
    private static final int MAX_RETRY = 3;

    /** 数量精度：与表字段 decimal(18,4) 对齐 */
    private static final int SCALE_QTY = 4;

    /** 金额精度：与表字段 decimal(18,2) 对齐 */
    private static final int SCALE_AMOUNT = 2;

    /** 预占状态：生效中 */
    private static final int RESERVATION_ACTIVE = 0;

    /** 预占状态：已核销（全部出完） */
    private static final int RESERVATION_CONSUMED = 1;

    /** 仓库级锁定行的货位 ID：预占统一记在货位 0 的汇总行上，与 ReservationService 保持一致 */
    private static final long WAREHOUSE_LEVEL_LOCATION = 0L;

    private final InvStockMapper invStockMapper;
    private final InvStockTxnMapper invStockTxnMapper;
    private final InvReservationMapper invReservationMapper;
    private final StockDocNoService stockDocNoService;

    /**
     * 入库过账：一张单据一次提交，逐行加库存并写台账。
     * 幂等分两层：先按单据查台账拦截重复提交，再由台账唯一键 (biz_type,biz_doc_no,line_no) 兜底。
     */
    @Transactional(rollbackFor = Exception.class)
    public void inbound(StockInboundRequest request) {
        validateRequest(request);

        Long postedRows = invStockTxnMapper.selectCount(new LambdaQueryWrapper<InvStockTxn>()
                .eq(InvStockTxn::getBizType, request.getBizType())
                .eq(InvStockTxn::getBizDocNo, request.getBizDocNo()));
        if (postedRows != null && postedRows > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "单据 " + request.getBizDocNo() + " 已入库，禁止重复提交");
        }

        // 同事务逐行处理：任一行失败（校验 / 并发冲突 / 唯一键冲突）全部回滚
        for (StockInboundLineDTO line : request.getLines()) {
            applyInboundLine(request, line);
        }

        log.info("库存入库过账完成，单据={}，行数={}", request.getBizDocNo(), request.getLines().size());
    }

    /**
     * 出库过账：一张单据一次提交，逐行校验可用量、扣减库存并写台账。
     * 任一行库存不足则抛业务异常，整个事务回滚，不会出现部分出库。
     * 幂等分两层：先按单据查台账拦截重复提交，再由台账唯一键 (biz_type,biz_doc_no,line_no) 兜底。
     * 返回每行出库成本（过账时刻的移动加权均价），供调用方回写单据成本字段。
     */
    @Transactional(rollbackFor = Exception.class)
    public List<StockOutboundCostDTO> outbound(StockOutboundRequest request) {
        validateOutboundRequest(request);

        Long postedRows = invStockTxnMapper.selectCount(new LambdaQueryWrapper<InvStockTxn>()
                .eq(InvStockTxn::getBizType, request.getBizType())
                .eq(InvStockTxn::getBizDocNo, request.getBizDocNo()));
        if (postedRows != null && postedRows > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "单据 " + request.getBizDocNo() + " 已出库，禁止重复提交");
        }

        List<StockOutboundCostDTO> costs = new ArrayList<>();
        for (StockOutboundLineDTO line : request.getLines()) {
            costs.add(applyOutboundLine(request, line));
        }

        log.info("库存出库过账完成，单据={}，行数={}", request.getBizDocNo(), request.getLines().size());
        return costs;
    }

    /**
     * 单行出库：校验可用量充足后按乐观锁扣减货位库存，均价不变，再写台账。
     * 出库不改变移动加权平均成本——均价只在入库时重算，保证库存金额口径稳定。
     *
     * 预占核销（请求带 releaseBizDocNo 且行带 refLineNo 时）：
     * 锁定记在 (物料, 仓库, 货位=0) 的仓库级锁定行上，本行出库的可用量 =
     * 货位在库 − max(0, 总锁定 − 本行剩余预占) —— 本行自己的预占部分允许本次出掉，
     * 其他单据占用的部分仍然不可动。若出库货位就是 0（未启用货位管理），
     * 锁定行与库存行为同一行，锁定量只扣一次。出库成功后：锁定行 qty_locked 递减、
     * 预占记录 qty 递减，归 0 置已核销。
     */
    private StockOutboundCostDTO applyOutboundLine(StockOutboundRequest request, StockOutboundLineDTO line) {
        BigDecimal qty = line.getQty().setScale(SCALE_QTY, RoundingMode.HALF_UP);

        // 本行待核销的预占记录（无预占需求时为 null）
        InvReservation reservation = null;
        if (StringUtils.hasText(request.getReleaseBizDocNo()) && line.getRefLineNo() != null) {
            reservation = invReservationMapper.selectOne(new LambdaQueryWrapper<InvReservation>()
                    .eq(InvReservation::getBizType, request.getReleaseBizType())
                    .eq(InvReservation::getBizDocNo, request.getReleaseBizDocNo())
                    .eq(InvReservation::getLineNo, line.getRefLineNo())
                    .eq(InvReservation::getStatus, RESERVATION_ACTIVE));
            if (reservation == null) {
                throw new BusinessException(ResultCode.CONFLICT,
                        "第 " + line.getLineNo() + " 行找不到生效中的预占记录（来源行 "
                                + line.getRefLineNo() + "），无法核销出库");
            }
            if (reservation.getQty().compareTo(qty) < 0) {
                throw new BusinessException(ResultCode.CONFLICT,
                        "第 " + line.getLineNo() + " 行出库数量超过剩余预占量 "
                                + reservation.getQty().stripTrailingZeros().toPlainString());
            }
        }

        Long stockId = null;
        for (int attempt = 1; attempt <= MAX_RETRY; attempt++) {
            InvStock stock = stockId == null
                    ? findStock(line.getMaterialId(), line.getWarehouseId(), line.getLocationId())
                    : invStockMapper.selectById(stockId);
            if (stock == null) {
                throw new BusinessException(ResultCode.CONFLICT,
                        "第 " + line.getLineNo() + " 行无库存记录，无法出库");
            }
            stockId = stock.getId();

            // 可用量 = 货位在库 − max(0, 总锁定 − 本行剩余预占)。
            // 总锁定 = 货位行锁定 + 仓库级锁定行(location_id=0)锁定；
            // 但当出库货位恰为 0（未启用货位管理）时，两行是同一行，锁定量只计一次，
            // 否则自己的预占会被重复扣减导致"有货发不出"。
            BigDecimal rowLocked = stock.getQtyLocked() == null ? BigDecimal.ZERO : stock.getQtyLocked();
            BigDecimal totalLocked = rowLocked;
            InvStock lockRow = findStock(line.getMaterialId(), line.getWarehouseId(), WAREHOUSE_LEVEL_LOCATION);
            if (lockRow != null && !lockRow.getId().equals(stock.getId())) {
                BigDecimal warehouseLocked = lockRow.getQtyLocked() == null ? BigDecimal.ZERO : lockRow.getQtyLocked();
                totalLocked = rowLocked.add(warehouseLocked);
            }
            BigDecimal ownReserved = BigDecimal.ZERO;
            if (reservation != null) {
                ownReserved = reservation.getQty();
            }
            BigDecimal othersLocked = totalLocked.subtract(ownReserved).max(BigDecimal.ZERO);
            BigDecimal available = stock.getQtyOnHand().subtract(othersLocked);
            if (available.compareTo(qty) < 0) {
                throw new BusinessException(ResultCode.CONFLICT,
                        "第 " + line.getLineNo() + " 行库存不足：可用 " + available.stripTrailingZeros().toPlainString()
                                + "，需出库 " + qty.stripTrailingZeros().toPlainString());
            }

            BigDecimal qtyBefore = stock.getQtyOnHand();
            BigDecimal unitCost = stock.getAvgCost();
            stock.setQtyOnHand(qtyBefore.subtract(qty));

            if (invStockMapper.updateById(stock) > 0) {
                // 扣减货位库存成功后核销预占：锁定量与预占剩余量同步递减
                if (reservation != null) {
                    consumeReservation(line, qty, reservation);
                }
                insertOutboundTxn(request, line, qtyBefore, stock.getQtyOnHand(), qty, unitCost);

                StockOutboundCostDTO cost = new StockOutboundCostDTO();
                cost.setLineNo(line.getLineNo());
                cost.setUnitCost(unitCost);
                cost.setAmount(qty.multiply(unitCost).setScale(SCALE_AMOUNT, RoundingMode.HALF_UP));
                return cost;
            }
            log.warn("库存出库乐观锁冲突，库存ID={}，第 {} 次重试", stockId, attempt);
        }
        throw new BusinessException(ResultCode.CONFLICT, "库存并发更新冲突，请稍后重试");
    }

    /**
     * 核销预占：仓库级锁定行 qty_locked 递减、预占记录 qty 递减，归 0 置已核销并写核销时间。
     * 与货位扣减在同一事务内，任一失败整体回滚。
     */
    private void consumeReservation(StockOutboundLineDTO line, BigDecimal qty, InvReservation reservation) {
        Long lockId = null;
        for (int attempt = 1; attempt <= MAX_RETRY; attempt++) {
            InvStock lockRow = lockId == null
                    ? findStock(line.getMaterialId(), line.getWarehouseId(), WAREHOUSE_LEVEL_LOCATION)
                    : invStockMapper.selectById(lockId);
            if (lockRow == null) {
                throw new BusinessException(ResultCode.CONFLICT,
                        "第 " + line.getLineNo() + " 行核销失败：仓库级锁定记录不存在，数据不一致");
            }
            lockId = lockRow.getId();
            BigDecimal locked = lockRow.getQtyLocked() == null ? BigDecimal.ZERO : lockRow.getQtyLocked();
            if (locked.compareTo(qty) < 0) {
                throw new BusinessException(ResultCode.CONFLICT,
                        "第 " + line.getLineNo() + " 行核销失败：仓库级锁定量不足，数据不一致");
            }
            lockRow.setQtyLocked(locked.subtract(qty));
            if (invStockMapper.updateById(lockRow) > 0) {
                break;
            }
            if (attempt == MAX_RETRY) {
                throw new BusinessException(ResultCode.CONFLICT, "库存并发更新冲突，请稍后重试");
            }
            log.warn("预占核销乐观锁冲突，库存ID={}，第 {} 次重试", lockId, attempt);
        }

        BigDecimal remaining = reservation.getQty().subtract(qty);
        int updated = invReservationMapper.update(null,
                new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<InvReservation>()
                        .eq(InvReservation::getId, reservation.getId())
                        .eq(InvReservation::getStatus, RESERVATION_ACTIVE)
                        .set(InvReservation::getQty, remaining)
                        .set(remaining.compareTo(BigDecimal.ZERO) == 0,
                                InvReservation::getStatus, RESERVATION_CONSUMED)
                        .set(remaining.compareTo(BigDecimal.ZERO) == 0,
                                InvReservation::getConfirmTime, LocalDateTime.now()));
        if (updated == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "预占记录已变化，请刷新后重试");
        }
    }

    /**
     * 写出库台账：方向=出库，单位成本取过账时刻的移动加权均价。
     */
    private void insertOutboundTxn(StockOutboundRequest request, StockOutboundLineDTO line,
                                   BigDecimal qtyBefore, BigDecimal qtyAfter, BigDecimal qty, BigDecimal unitCost) {
        InvStockTxn txn = new InvStockTxn();
        txn.setTxnNo(stockDocNoService.nextTxnNo());
        txn.setBizType(request.getBizType());
        txn.setBizDocNo(request.getBizDocNo());
        txn.setLineNo(line.getLineNo());
        txn.setDirection(DIRECTION_OUT);
        txn.setQty(qty);
        txn.setQtyBefore(qtyBefore);
        txn.setQtyAfter(qtyAfter);
        txn.setUnitCost(unitCost);
        txn.setAmount(qty.multiply(unitCost).setScale(SCALE_AMOUNT, RoundingMode.HALF_UP));
        txn.setMaterialId(line.getMaterialId());
        txn.setWarehouseId(line.getWarehouseId());
        txn.setLocationId(line.getLocationId());
        txn.setOperator(StringUtils.hasText(request.getOperator()) ? request.getOperator() : "");
        txn.setRemark("");

        try {
            invStockTxnMapper.insert(txn);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "单据 " + request.getBizDocNo() + " 第 " + line.getLineNo() + " 行已出库，禁止重复提交");
        }
    }

    /**
     * 出库请求校验：业务类型、单据号、明细必填；每行数量必须为正；货位空值落 0。
     */
    private void validateOutboundRequest(StockOutboundRequest request) {
        if (request == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "出库请求不能为空");
        }
        if (request.getBizType() == null
                || (request.getBizType() != BIZ_TYPE_SAL_OUTBOUND && request.getBizType() != BIZ_TYPE_PRD_ISSUE)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的出库业务类型：" + request.getBizType());
        }
        if (!StringUtils.hasText(request.getBizDocNo())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "业务单据号不能为空");
        }
        List<StockOutboundLineDTO> lines = request.getLines();
        if (lines == null || lines.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "出库明细不能为空");
        }

        for (StockOutboundLineDTO line : lines) {
            if (line.getLineNo() == null || line.getMaterialId() == null || line.getWarehouseId() == null) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "出库明细缺少行号、物料或仓库");
            }
            if (line.getQty() == null || line.getQty().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "第 " + line.getLineNo() + " 行出库数量必须大于 0");
            }
            if (line.getLocationId() == null) {
                line.setLocationId(0L);
            }
        }
    }

    /**
     * 单行入库：余额不存在则新建，存在则按乐观锁累加并重算加权平均成本，随后写台账。
     * 物料 / 仓库 / 货位的存在性与启停状态由调用方（trade）通过主数据接口提前校验，库存服务不跨库查主数据。
     */
    private void applyInboundLine(StockInboundRequest request, StockInboundLineDTO line) {
        BigDecimal qty = line.getQty().setScale(SCALE_QTY, RoundingMode.HALF_UP);
        BigDecimal unitCost = line.getUnitCost().setScale(SCALE_QTY, RoundingMode.HALF_UP);

        InvStock stock = findStock(line.getMaterialId(), line.getWarehouseId(), line.getLocationId());
        if (stock == null) {
            stock = createStock(line, qty, unitCost);
        } else {
            stock = increaseStock(stock, qty, unitCost);
        }

        insertTxn(request, line, stock, qty, unitCost);
    }

    /**
     * 按唯一键查库存余额：同一物料 + 仓库 + 货位只有一条记录。
     */
    private InvStock findStock(Long materialId, Long warehouseId, Long locationId) {
        return invStockMapper.selectOne(new LambdaQueryWrapper<InvStock>()
                .eq(InvStock::getMaterialId, materialId)
                .eq(InvStock::getWarehouseId, warehouseId)
                .eq(InvStock::getLocationId, locationId));
    }

    /**
     * 新建库存余额：首次入库数量直接等于入库量，平均成本取本次单价。
     */
    private InvStock createStock(StockInboundLineDTO line, BigDecimal qty, BigDecimal unitCost) {
        InvStock stock = new InvStock();
        stock.setMaterialId(line.getMaterialId());
        stock.setWarehouseId(line.getWarehouseId());
        stock.setLocationId(line.getLocationId());
        stock.setQtyOnHand(qty);
        // 锁库数量初始为 0，入库不产生锁库
        stock.setQtyLocked(BigDecimal.ZERO);
        stock.setAvgCost(unitCost);
        // 显式置 0，保证乐观锁从第一版开始计数
        stock.setVersion(0);
        try {
            invStockMapper.insert(stock);
        } catch (DuplicateKeyException e) {
            // 并发首次入库同一料号同一货位时，唯一键 uk_stock 会拦住后到的一方
            throw new BusinessException(ResultCode.CONFLICT, "库存余额并发创建冲突，请稍后重试");
        }
        return stock;
    }

    /**
     * 已有余额累加：乐观锁冲突时重新读取最新版本再试，最多重试 MAX_RETRY 次。
     * updateById 返回 0 行说明 version 已被其他事务推进，直接覆盖会丢库存，必须重读重算。
     */
    private InvStock increaseStock(InvStock stock, BigDecimal qty, BigDecimal unitCost) {
        Long stockId = stock.getId();
        for (int attempt = 1; attempt <= MAX_RETRY; attempt++) {
            InvStock latest = invStockMapper.selectById(stockId);
            if (latest == null) {
                throw new BusinessException(ResultCode.CONFLICT, "库存余额记录已变化，请重试");
            }

            BigDecimal qtyBefore = latest.getQtyOnHand();
            BigDecimal avgCostBefore = latest.getAvgCost();
            latest.setQtyOnHand(qtyBefore.add(qty));
            latest.setAvgCost(calculateAvgCost(qtyBefore, avgCostBefore, qty, unitCost));

            if (invStockMapper.updateById(latest) > 0) {
                return latest;
            }
            log.warn("库存乐观锁冲突，库存ID={}，第 {} 次重试", stockId, attempt);
        }
        throw new BusinessException(ResultCode.CONFLICT, "库存并发更新冲突，请稍后重试");
    }

    /**
     * 移动加权平均成本：
     * 新均价 = (原库存数量 × 原均价 + 本次入库数量 × 本次单价) / (原库存数量 + 本次入库数量)。
     * 原库存为 0 时直接取本次单价，避免除零。
     */
    private BigDecimal calculateAvgCost(BigDecimal qtyBefore, BigDecimal avgCostBefore,
                                        BigDecimal inQty, BigDecimal unitCost) {
        BigDecimal totalQty = qtyBefore.add(inQty);
        if (totalQty.compareTo(BigDecimal.ZERO) <= 0) {
            return unitCost;
        }
        BigDecimal amountBefore = qtyBefore.multiply(avgCostBefore == null ? BigDecimal.ZERO : avgCostBefore);
        BigDecimal totalAmount = amountBefore.add(inQty.multiply(unitCost));
        return totalAmount.divide(totalQty, SCALE_QTY, RoundingMode.HALF_UP);
    }

    /**
     * 写库存台账：记录变动前后数量，便于按单据追溯。
     * 唯一键冲突说明并发重复提交，转成业务冲突返回，而不是抛 500。
     */
    private void insertTxn(StockInboundRequest request, StockInboundLineDTO line,
                           InvStock stock, BigDecimal qty, BigDecimal unitCost) {
        InvStockTxn txn = new InvStockTxn();
        txn.setTxnNo(stockDocNoService.nextTxnNo());
        txn.setBizType(request.getBizType());
        txn.setBizDocNo(request.getBizDocNo());
        txn.setLineNo(line.getLineNo());
        txn.setDirection(DIRECTION_IN);
        txn.setQty(qty);
        // 变动前 = 变动后 - 本次入库量
        txn.setQtyBefore(stock.getQtyOnHand().subtract(qty));
        txn.setQtyAfter(stock.getQtyOnHand());
        txn.setUnitCost(unitCost);
        txn.setAmount(qty.multiply(unitCost).setScale(SCALE_AMOUNT, RoundingMode.HALF_UP));
        txn.setMaterialId(line.getMaterialId());
        txn.setWarehouseId(line.getWarehouseId());
        txn.setLocationId(line.getLocationId());
        txn.setOperator(StringUtils.hasText(request.getOperator()) ? request.getOperator() : "");
        // 数据库该列 NOT NULL 默认空串，显式置空避免插入 null
        txn.setRemark("");

        try {
            invStockTxnMapper.insert(txn);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "单据 " + request.getBizDocNo() + " 第 " + line.getLineNo() + " 行已入库，禁止重复提交");
        }
    }

    /**
     * 请求校验：单据号、业务类型、明细必填；每行数量必须为正、单价不能为空。
     */
    private void validateRequest(StockInboundRequest request) {
        if (request == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "入库请求不能为空");
        }
        if (request.getBizType() == null
                || (request.getBizType() != BIZ_TYPE_PUR_INBOUND
                && request.getBizType() != BIZ_TYPE_PRD_COMPLETION)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的入库业务类型：" + request.getBizType());
        }
        if (!StringUtils.hasText(request.getBizDocNo())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "业务单据号不能为空");
        }
        List<StockInboundLineDTO> lines = request.getLines();
        if (lines == null || lines.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "入库明细不能为空");
        }

        for (StockInboundLineDTO line : lines) {
            if (line.getLineNo() == null || line.getMaterialId() == null || line.getWarehouseId() == null) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "入库明细缺少行号、物料或仓库");
            }
            if (line.getQty() == null || line.getQty().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "第 " + line.getLineNo() + " 行入库数量必须大于 0");
            }
            if (line.getUnitCost() == null || line.getUnitCost().compareTo(BigDecimal.ZERO) < 0) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "第 " + line.getLineNo() + " 行入库单价不能为空且不能为负数");
            }
            // 货位未指定时落 0，与表默认值保持一致，便于唯一键匹配
            if (line.getLocationId() == null) {
                line.setLocationId(0L);
            }
        }
    }
}
