package com.zhiyun.erp.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.trade.dto.FinPayableQuery;
import com.zhiyun.erp.trade.dto.FinPayableSaveDTO;
import com.zhiyun.erp.trade.entity.FinPayable;
import com.zhiyun.erp.trade.mapper.FinPayableMapper;
import com.zhiyun.erp.trade.vo.FinPayableVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 应付单服务：与 FinReceivableService 平行。
 * 状态机：0 未付款 → 1 部分付款 → 2 已付清；0/1 可作废为 3。
 */
@Service
@RequiredArgsConstructor
public class FinPayableService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    public static final int STATUS_UNPAID = 0;
    public static final int STATUS_PARTIAL = 1;
    public static final int STATUS_PAID = 2;
    public static final int STATUS_VOID = 3;

    private static final Long CURRENT_USER = 0L;

    private final AtomicLong seq = new AtomicLong(1);

    private final FinPayableMapper finPayableMapper;

    /**
     * 分页查询应付单。
     */
    public PageResult<FinPayableVO> page(FinPayableQuery query) {
        Page<FinPayable> page = new Page<>(query.getPageNo(), query.getPageSize());

        LambdaQueryWrapper<FinPayable> wrapper = new LambdaQueryWrapper<FinPayable>()
                .like(StringUtils.hasText(query.getKeyword()), FinPayable::getApNo, query.getKeyword())
                .eq(query.getSupplierId() != null, FinPayable::getSupplierId, query.getSupplierId())
                .eq(query.getStatus() != null, FinPayable::getStatus, query.getStatus())
                .orderByDesc(FinPayable::getCreateTime);

        finPayableMapper.selectPage(page, wrapper);

        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(),
                page.getRecords().stream().map(this::toVO).toList());
    }

    /**
     * 查询应付单详情。
     */
    public FinPayableVO getDetail(Long id) {
        FinPayable p = finPayableMapper.selectById(id);
        if (p == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "应付单不存在");
        }
        return toVO(p);
    }

    /**
     * 查询所有未付清应付（status 0/1），供前端核销时选择。
     */
    public List<FinPayableVO> listUnpaid() {
        List<FinPayable> list = finPayableMapper.selectList(new LambdaQueryWrapper<FinPayable>()
                .in(FinPayable::getStatus, STATUS_UNPAID, STATUS_PARTIAL)
                .orderByDesc(FinPayable::getCreateTime));
        return list.stream().map(this::toVO).toList();
    }

    /**
     * 新增应付单：生成 apNo，插入。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(FinPayableSaveDTO dto) {
        FinPayable p = new FinPayable();
        p.setApNo(dto.getApNo() == null || dto.getApNo().isBlank() ? nextApNo() : dto.getApNo());
        p.setInvoiceId(dto.getInvoiceId());
        p.setSourceDocNo(dto.getSourceDocNo());
        p.setSupplierId(dto.getSupplierId());
        p.setAmount(dto.getAmount());
        p.setPaidAmount(BigDecimal.ZERO);
        p.setDueDate(dto.getDueDate());
        p.setStatus(STATUS_UNPAID);
        p.setCreateBy(CURRENT_USER);
        p.setUpdateBy(CURRENT_USER);
        finPayableMapper.insert(p);
        return p.getId();
    }

    /**
     * 修改应付单：只有未付款（0）可改。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(FinPayableSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "应付单 ID 不能为空");
        }
        FinPayable existing = finPayableMapper.selectById(dto.getId());
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "应付单不存在");
        }
        if (existing.getStatus() != STATUS_UNPAID) {
            throw new BusinessException(ResultCode.CONFLICT, "只有未付款状态可以修改");
        }

        int rows = finPayableMapper.update(null, new LambdaUpdateWrapper<FinPayable>()
                .eq(FinPayable::getId, dto.getId())
                .eq(FinPayable::getStatus, STATUS_UNPAID)
                .set(FinPayable::getSupplierId, dto.getSupplierId())
                .set(FinPayable::getAmount, dto.getAmount())
                .set(FinPayable::getDueDate, dto.getDueDate())
                .set(FinPayable::getSourceDocNo, dto.getSourceDocNo())
                .set(FinPayable::getInvoiceId, dto.getInvoiceId())
                .set(FinPayable::getUpdateBy, CURRENT_USER));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "状态已变化，请刷新后重试");
        }
    }

    /**
     * 作废应付单：0/1 → 3。已付清不能作废。
     */
    @Transactional(rollbackFor = Exception.class)
    public void voided(Long id) {
        FinPayable p = finPayableMapper.selectById(id);
        if (p == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "应付单不存在");
        }
        if (p.getStatus() == STATUS_PAID) {
            throw new BusinessException(ResultCode.CONFLICT, "已付清的应付单不能作废");
        }
        if (p.getStatus() == STATUS_VOID) {
            return;
        }
        int rows = finPayableMapper.update(null, new LambdaUpdateWrapper<FinPayable>()
                .eq(FinPayable::getId, id)
                .in(FinPayable::getStatus, STATUS_UNPAID, STATUS_PARTIAL)
                .set(FinPayable::getStatus, STATUS_VOID)
                .set(FinPayable::getUpdateBy, CURRENT_USER));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "状态已变化，请刷新后重试");
        }
    }

    /**
     * 删除应付单：只有未付款（0）可删。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        FinPayable p = finPayableMapper.selectById(id);
        if (p == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "应付单不存在");
        }
        if (p.getStatus() != STATUS_UNPAID) {
            throw new BusinessException(ResultCode.CONFLICT, "只有未付款状态可以删除");
        }
        finPayableMapper.deleteById(id);
    }

    /**
     * 根据 ID 查询，给 WriteOffService 用。
     */
    public FinPayable getById(Long id) {
        return finPayableMapper.selectById(id);
    }

    /**
     * 核销成功后累加已付金额、更新状态，内部调用。
     */
    public void applyPay(Long id, BigDecimal payAmount) {
        FinPayable p = finPayableMapper.selectById(id);
        if (p == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "应付单不存在");
        }
        BigDecimal newPaid = (p.getPaidAmount() == null ? BigDecimal.ZERO : p.getPaidAmount())
                .add(payAmount);
        int newStatus;
        int cmp = newPaid.compareTo(p.getAmount());
        if (cmp >= 0) {
            newStatus = STATUS_PAID;
            newPaid = p.getAmount();
        } else {
            newStatus = STATUS_PARTIAL;
        }
        finPayableMapper.update(null, new LambdaUpdateWrapper<FinPayable>()
                .eq(FinPayable::getId, id)
                .set(FinPayable::getPaidAmount, newPaid)
                .set(FinPayable::getStatus, newStatus)
                .set(FinPayable::getUpdateBy, CURRENT_USER));
    }

    /**
     * 反核销后回退已付金额、重算状态，内部调用。
     */
    public void rollbackPay(Long id, BigDecimal rollbackAmount) {
        FinPayable p = finPayableMapper.selectById(id);
        if (p == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "应付单不存在");
        }
        BigDecimal newPaid = (p.getPaidAmount() == null ? BigDecimal.ZERO : p.getPaidAmount())
                .subtract(rollbackAmount);
        if (newPaid.compareTo(BigDecimal.ZERO) < 0) {
            newPaid = BigDecimal.ZERO;
        }
        int newStatus = newPaid.compareTo(BigDecimal.ZERO) == 0 ? STATUS_UNPAID : STATUS_PARTIAL;
        finPayableMapper.update(null, new LambdaUpdateWrapper<FinPayable>()
                .eq(FinPayable::getId, id)
                .set(FinPayable::getPaidAmount, newPaid)
                .set(FinPayable::getStatus, newStatus)
                .set(FinPayable::getUpdateBy, CURRENT_USER));
    }

    private String nextApNo() {
        return "AP" + LocalDate.now().format(DATE_FMT) + String.format("%04d", seq.getAndIncrement());
    }

    private FinPayableVO toVO(FinPayable p) {
        FinPayableVO vo = new FinPayableVO();
        vo.setId(p.getId());
        vo.setApNo(p.getApNo());
        vo.setInvoiceId(p.getInvoiceId());
        vo.setSourceDocNo(p.getSourceDocNo());
        vo.setSupplierId(p.getSupplierId());
        vo.setAmount(p.getAmount());
        vo.setPaidAmount(p.getPaidAmount() == null ? BigDecimal.ZERO : p.getPaidAmount());
        vo.setDueDate(p.getDueDate());
        vo.setStatus(p.getStatus());
        vo.setBalanceAmount(vo.getAmount().subtract(vo.getPaidAmount()));
        vo.setCreateTime(p.getCreateTime());
        vo.setUpdateTime(p.getUpdateTime());
        return vo;
    }
}
