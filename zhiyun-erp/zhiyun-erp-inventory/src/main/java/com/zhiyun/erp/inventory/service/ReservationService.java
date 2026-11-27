package com.zhiyun.erp.inventory.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.zhiyun.erp.api.dto.StockReleaseRequest;
import com.zhiyun.erp.api.dto.StockReserveLineDTO;
import com.zhiyun.erp.api.dto.StockReserveRequest;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.inventory.entity.InvReservation;
import com.zhiyun.erp.inventory.entity.InvStock;
import com.zhiyun.erp.inventory.mapper.InvReservationMapper;
import com.zhiyun.erp.inventory.mapper.InvStockMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 库存预占服务：销售订单审核时锁定库存，防止超卖。
 *
 * 锁定模型：预占不指定货位，统一记在 (物料, 仓库, 货位=0) 的仓库级锁定行的
 * qty_locked 上（该行 qty_on_hand 恒为 0，只作锁定计数器）。
 * 仓库级可用量 = Σ 该物料在本仓所有货位的 qty_on_hand − 仓库级锁定行的 qty_locked。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationService {

    /** 业务类型：销售订单预占 */
    private static final int BIZ_TYPE_SAL_ORDER = 1;

    /** 预占状态：生效中 */
    private static final int STATUS_ACTIVE = 0;

    /** 预占状态：已释放（单据关闭） */
    private static final int STATUS_RELEASED = 2;

    /** 数量保留 4 位小数，与 DDL 一致 */
    private static final int SCALE_QTY = 4;

    /** 乐观锁最大重试次数 */
    private static final int MAX_RETRY = 3;

    /** 仓库级锁定行的货位 ID：0 表示整仓汇总，不属于任何具体货位 */
    private static final long WAREHOUSE_LEVEL_LOCATION = 0L;

    private final InvStockMapper invStockMapper;
    private final InvReservationMapper invReservationMapper;

    /**
     * 库存预占：逐行校验仓库级可用量，累加锁定并写预占记录，同事务。
     * 幂等分两层：先按单据查预占记录拦截重复提交，再由唯一键 (biz_type,biz_doc_no,line_no) 兜底。
     */
    @Transactional(rollbackFor = Exception.class)
    public void reserve(StockReserveRequest request) {
        validateReserveRequest(request);

        Long existing = invReservationMapper.selectCount(new LambdaQueryWrapper<InvReservation>()
                .eq(InvReservation::getBizType, request.getBizType())
                .eq(InvReservation::getBizDocNo, request.getBizDocNo()));
        if (existing != null && existing > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "单据 " + request.getBizDocNo() + " 已预占，禁止重复提交");
        }

        for (StockReserveLineDTO line : request.getLines()) {
            applyReserveLine(request, line);
        }
        log.info("库存预占完成，单据={}，行数={}", request.getBizDocNo(), request.getLines().size());
    }

    /**
     * 单行预占：校验仓库级可用量后累加 (物料, 仓库, 0) 行的锁定量，写预占记录。
     */
    private void applyReserveLine(StockReserveRequest request, StockReserveLineDTO line) {
        BigDecimal qty = line.getQty().setScale(SCALE_QTY, RoundingMode.HALF_UP);

        for (int attempt = 1; attempt <= MAX_RETRY; attempt++) {
            // 仓库级可用量 = 全部货位在库之和 − 仓库级锁定行的锁定量
            BigDecimal onHand = sumOnHand(line.getMaterialId(), request.getWarehouseId());
            InvStock lockRow = findStock(line.getMaterialId(), request.getWarehouseId(), WAREHOUSE_LEVEL_LOCATION);
            BigDecimal locked = lockRow == null ? BigDecimal.ZERO : nullToZero(lockRow.getQtyLocked());
            BigDecimal available = onHand.subtract(locked);
            if (available.compareTo(qty) < 0) {
                throw new BusinessException(ResultCode.CONFLICT,
                        "第 " + line.getLineNo() + " 行库存不足：仓库可用 " + available.stripTrailingZeros().toPlainString()
                                + "，需预占 " + qty.stripTrailingZeros().toPlainString());
            }

            if (lockRow == null) {
                // 仓库级锁定行不存在则新建（在库恒 0，只作锁定计数器）；并发新建撞唯一键时重试
                lockRow = new InvStock();
                lockRow.setMaterialId(line.getMaterialId());
                lockRow.setWarehouseId(request.getWarehouseId());
                lockRow.setLocationId(WAREHOUSE_LEVEL_LOCATION);
                lockRow.setQtyOnHand(BigDecimal.ZERO);
                lockRow.setQtyLocked(qty);
                lockRow.setAvgCost(BigDecimal.ZERO);
                lockRow.setVersion(0);
                try {
                    invStockMapper.insert(lockRow);
                } catch (DuplicateKeyException e) {
                    log.warn("仓库级锁定行并发创建，物料={}，第 {} 次重试", line.getMaterialId(), attempt);
                    continue;
                }
            } else {
                lockRow.setQtyLocked(locked.add(qty));
                if (invStockMapper.updateById(lockRow) == 0) {
                    log.warn("预占乐观锁冲突，库存ID={}，第 {} 次重试", lockRow.getId(), attempt);
                    continue;
                }
            }

            insertReservation(request, line, qty);
            return;
        }
        throw new BusinessException(ResultCode.CONFLICT, "库存并发更新冲突，请稍后重试");
    }

    /**
     * 写预占记录：状态生效中；过期时间取 1 年（当前由单据生命周期显式核销/释放，该字段预留自动释放）。
     */
    private void insertReservation(StockReserveRequest request, StockReserveLineDTO line, BigDecimal qty) {
        InvReservation reservation = new InvReservation();
        reservation.setBizType(request.getBizType());
        reservation.setBizDocNo(request.getBizDocNo());
        reservation.setLineNo(line.getLineNo());
        reservation.setMaterialId(line.getMaterialId());
        reservation.setWarehouseId(request.getWarehouseId());
        reservation.setLocationId(WAREHOUSE_LEVEL_LOCATION);
        reservation.setQty(qty);
        reservation.setStatus(STATUS_ACTIVE);
        reservation.setExpireTime(LocalDateTime.now().plusYears(1));
        try {
            invReservationMapper.insert(reservation);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "单据 " + request.getBizDocNo() + " 第 " + line.getLineNo() + " 行已预占，禁止重复提交");
        }
    }

    /**
     * 整单释放：销售订单关闭时调用。逐行把剩余预占量从仓库级锁定行扣掉，状态置已释放。
     * 已核销的行（qty 已归 0）不在 status=0 范围内，天然跳过。
     */
    @Transactional(rollbackFor = Exception.class)
    public void release(StockReleaseRequest request) {
        if (request == null || request.getBizType() == null || request.getBizType() != BIZ_TYPE_SAL_ORDER
                || !StringUtils.hasText(request.getBizDocNo()) || request.getWarehouseId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "释放请求缺少业务类型、单据号或仓库");
        }

        List<InvReservation> activeLines = invReservationMapper.selectList(new LambdaQueryWrapper<InvReservation>()
                .eq(InvReservation::getBizType, request.getBizType())
                .eq(InvReservation::getBizDocNo, request.getBizDocNo())
                .eq(InvReservation::getStatus, STATUS_ACTIVE));
        if (activeLines.isEmpty()) {
            log.info("单据 {} 无生效中的预占，释放跳过", request.getBizDocNo());
            return;
        }

        for (InvReservation reservation : activeLines) {
            BigDecimal qty = reservation.getQty();
            if (qty.compareTo(BigDecimal.ZERO) > 0) {
                subtractLocked(reservation.getMaterialId(), request.getWarehouseId(), qty, reservation.getLineNo());
            }
            invReservationMapper.update(null, new LambdaUpdateWrapper<InvReservation>()
                    .eq(InvReservation::getId, reservation.getId())
                    .eq(InvReservation::getStatus, STATUS_ACTIVE)
                    .set(InvReservation::getStatus, STATUS_RELEASED)
                    .set(InvReservation::getConfirmTime, LocalDateTime.now()));
        }
        log.info("预占释放完成，单据={}，行数={}", request.getBizDocNo(), activeLines.size());
    }

    /**
     * 仓库级锁定行扣减锁定量：乐观锁重试；锁定量不足视为数据不一致，直接报错暴露问题。
     */
    private void subtractLocked(Long materialId, Long warehouseId, BigDecimal qty, Integer lineNo) {
        for (int attempt = 1; attempt <= MAX_RETRY; attempt++) {
            InvStock lockRow = findStock(materialId, warehouseId, WAREHOUSE_LEVEL_LOCATION);
            if (lockRow == null || nullToZero(lockRow.getQtyLocked()).compareTo(qty) < 0) {
                throw new BusinessException(ResultCode.CONFLICT,
                        "预占第 " + lineNo + " 行释放失败：仓库级锁定量不足，数据不一致");
            }
            lockRow.setQtyLocked(lockRow.getQtyLocked().subtract(qty));
            if (invStockMapper.updateById(lockRow) > 0) {
                return;
            }
            log.warn("释放乐观锁冲突，库存ID={}，第 {} 次重试", lockRow.getId(), attempt);
        }
        throw new BusinessException(ResultCode.CONFLICT, "库存并发更新冲突，请稍后重试");
    }

    /** 该物料在本仓所有货位的在库总量（含仓库级锁定行，其 qty_on_hand 恒为 0，不影响求和） */
    private BigDecimal sumOnHand(Long materialId, Long warehouseId) {
        List<InvStock> rows = invStockMapper.selectList(new LambdaQueryWrapper<InvStock>()
                .select(InvStock::getQtyOnHand)
                .eq(InvStock::getMaterialId, materialId)
                .eq(InvStock::getWarehouseId, warehouseId));
        return rows.stream()
                .map(r -> nullToZero(r.getQtyOnHand()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** 按物料 + 仓库 + 货位查库存行，唯一键保证最多一条 */
    private InvStock findStock(Long materialId, Long warehouseId, Long locationId) {
        return invStockMapper.selectOne(new LambdaQueryWrapper<InvStock>()
                .eq(InvStock::getMaterialId, materialId)
                .eq(InvStock::getWarehouseId, warehouseId)
                .eq(InvStock::getLocationId, locationId));
    }

    private BigDecimal nullToZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /**
     * 预占请求校验：业务类型、单据号、仓库、明细必填；每行数量必须为正。
     */
    private void validateReserveRequest(StockReserveRequest request) {
        if (request == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "预占请求不能为空");
        }
        if (request.getBizType() == null || request.getBizType() != BIZ_TYPE_SAL_ORDER) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的预占业务类型：" + request.getBizType());
        }
        if (!StringUtils.hasText(request.getBizDocNo())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "业务单据号不能为空");
        }
        if (request.getWarehouseId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "预占仓库不能为空");
        }
        List<StockReserveLineDTO> lines = request.getLines();
        if (lines == null || lines.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "预占明细不能为空");
        }
        for (StockReserveLineDTO line : lines) {
            if (line.getLineNo() == null || line.getMaterialId() == null) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "预占明细缺少行号或物料");
            }
            if (line.getQty() == null || line.getQty().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "第 " + line.getLineNo() + " 行预占数量必须大于 0");
            }
        }
    }
}
