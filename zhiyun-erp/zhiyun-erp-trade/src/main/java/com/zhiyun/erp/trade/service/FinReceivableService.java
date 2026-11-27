package com.zhiyun.erp.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.trade.dto.FinReceivableQuery;
import com.zhiyun.erp.trade.dto.FinReceivableSaveDTO;
import com.zhiyun.erp.trade.entity.FinReceivable;
import com.zhiyun.erp.trade.mapper.FinReceivableMapper;
import com.zhiyun.erp.trade.vo.FinReceivableVO;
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
 * 应收单服务：单号生成、状态机流转。
 * 状态机：0 未收款 → 1 部分收款 → 2 已收清；0/1 可作废为 3。
 */
@Service
@RequiredArgsConstructor
public class FinReceivableService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    public static final int STATUS_UNPAID = 0;
    public static final int STATUS_PARTIAL = 1;
    public static final int STATUS_PAID = 2;
    public static final int STATUS_VOID = 3;

    private static final Long CURRENT_USER = 0L;

    private final AtomicLong seq = new AtomicLong(1);

    private final FinReceivableMapper finReceivableMapper;

    /**
     * 分页查询应收单。
     */
    public PageResult<FinReceivableVO> page(FinReceivableQuery query) {
        Page<FinReceivable> page = new Page<>(query.getPageNo(), query.getPageSize());

        LambdaQueryWrapper<FinReceivable> wrapper = new LambdaQueryWrapper<FinReceivable>()
                .like(StringUtils.hasText(query.getKeyword()), FinReceivable::getArNo, query.getKeyword())
                .eq(query.getCustomerId() != null, FinReceivable::getCustomerId, query.getCustomerId())
                .eq(query.getStatus() != null, FinReceivable::getStatus, query.getStatus())
                .orderByDesc(FinReceivable::getCreateTime);

        finReceivableMapper.selectPage(page, wrapper);

        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(),
                page.getRecords().stream().map(this::toVO).toList());
    }

    /**
     * 查询应收单详情。
     */
    public FinReceivableVO getDetail(Long id) {
        FinReceivable r = finReceivableMapper.selectById(id);
        if (r == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "应收单不存在");
        }
        return toVO(r);
    }

    /**
     * 查询所有未收清应收（status 0/1），供前端核销时选择。
     */
    public List<FinReceivableVO> listUnreceived() {
        List<FinReceivable> list = finReceivableMapper.selectList(new LambdaQueryWrapper<FinReceivable>()
                .in(FinReceivable::getStatus, STATUS_UNPAID, STATUS_PARTIAL)
                .orderByDesc(FinReceivable::getCreateTime));
        return list.stream().map(this::toVO).toList();
    }

    /**
     * 新增应收单：生成 arNo，插入。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(FinReceivableSaveDTO dto) {
        FinReceivable r = new FinReceivable();
        r.setArNo(dto.getArNo() == null || dto.getArNo().isBlank() ? nextArNo() : dto.getArNo());
        r.setInvoiceId(dto.getInvoiceId());
        r.setSourceDocNo(dto.getSourceDocNo());
        r.setCustomerId(dto.getCustomerId());
        r.setAmount(dto.getAmount());
        r.setReceivedAmount(BigDecimal.ZERO);
        r.setDueDate(dto.getDueDate());
        r.setStatus(STATUS_UNPAID);
        r.setCreateBy(CURRENT_USER);
        r.setUpdateBy(CURRENT_USER);
        finReceivableMapper.insert(r);
        return r.getId();
    }

    /**
     * 修改应收单：只有未收款（0）可改。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(FinReceivableSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "应收单 ID 不能为空");
        }
        FinReceivable existing = finReceivableMapper.selectById(dto.getId());
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "应收单不存在");
        }
        if (existing.getStatus() != STATUS_UNPAID) {
            throw new BusinessException(ResultCode.CONFLICT, "只有未收款状态可以修改");
        }

        int rows = finReceivableMapper.update(null, new LambdaUpdateWrapper<FinReceivable>()
                .eq(FinReceivable::getId, dto.getId())
                .eq(FinReceivable::getStatus, STATUS_UNPAID)
                .set(FinReceivable::getCustomerId, dto.getCustomerId())
                .set(FinReceivable::getAmount, dto.getAmount())
                .set(FinReceivable::getDueDate, dto.getDueDate())
                .set(FinReceivable::getSourceDocNo, dto.getSourceDocNo())
                .set(FinReceivable::getInvoiceId, dto.getInvoiceId())
                .set(FinReceivable::getUpdateBy, CURRENT_USER));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "状态已变化，请刷新后重试");
        }
    }

    /**
     * 作废应收单：0/1 → 3。已收清不能作废。
     */
    @Transactional(rollbackFor = Exception.class)
    public void voided(Long id) {
        FinReceivable r = finReceivableMapper.selectById(id);
        if (r == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "应收单不存在");
        }
        if (r.getStatus() == STATUS_PAID) {
            throw new BusinessException(ResultCode.CONFLICT, "已收清的应收单不能作废");
        }
        if (r.getStatus() == STATUS_VOID) {
            return;
        }
        int rows = finReceivableMapper.update(null, new LambdaUpdateWrapper<FinReceivable>()
                .eq(FinReceivable::getId, id)
                .in(FinReceivable::getStatus, STATUS_UNPAID, STATUS_PARTIAL)
                .set(FinReceivable::getStatus, STATUS_VOID)
                .set(FinReceivable::getUpdateBy, CURRENT_USER));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "状态已变化，请刷新后重试");
        }
    }

    /**
     * 删除应收单：只有未收款（0）可删。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        FinReceivable r = finReceivableMapper.selectById(id);
        if (r == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "应收单不存在");
        }
        if (r.getStatus() != STATUS_UNPAID) {
            throw new BusinessException(ResultCode.CONFLICT, "只有未收款状态可以删除");
        }
        finReceivableMapper.deleteById(id);
    }

    /**
     * 根据 ID 查询，给 WriteOffService 用。
     */
    public FinReceivable getById(Long id) {
        return finReceivableMapper.selectById(id);
    }

    /**
     * 核销成功后累加已收金额、更新状态，内部调用。
     */
    public void applyReceive(Long id, BigDecimal receiveAmount) {
        FinReceivable r = finReceivableMapper.selectById(id);
        if (r == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "应收单不存在");
        }
        BigDecimal newReceived = (r.getReceivedAmount() == null ? BigDecimal.ZERO : r.getReceivedAmount())
                .add(receiveAmount);
        int newStatus;
        int cmp = newReceived.compareTo(r.getAmount());
        if (cmp >= 0) {
            newStatus = STATUS_PAID;
            newReceived = r.getAmount();
        } else {
            newStatus = STATUS_PARTIAL;
        }
        finReceivableMapper.update(null, new LambdaUpdateWrapper<FinReceivable>()
                .eq(FinReceivable::getId, id)
                .set(FinReceivable::getReceivedAmount, newReceived)
                .set(FinReceivable::getStatus, newStatus)
                .set(FinReceivable::getUpdateBy, CURRENT_USER));
    }

    /**
     * 反核销后回退已收金额、重算状态，内部调用。
     */
    public void rollbackReceive(Long id, BigDecimal rollbackAmount) {
        FinReceivable r = finReceivableMapper.selectById(id);
        if (r == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "应收单不存在");
        }
        BigDecimal newReceived = (r.getReceivedAmount() == null ? BigDecimal.ZERO : r.getReceivedAmount())
                .subtract(rollbackAmount);
        if (newReceived.compareTo(BigDecimal.ZERO) < 0) {
            newReceived = BigDecimal.ZERO;
        }
        int newStatus = newReceived.compareTo(BigDecimal.ZERO) == 0 ? STATUS_UNPAID : STATUS_PARTIAL;
        finReceivableMapper.update(null, new LambdaUpdateWrapper<FinReceivable>()
                .eq(FinReceivable::getId, id)
                .set(FinReceivable::getReceivedAmount, newReceived)
                .set(FinReceivable::getStatus, newStatus)
                .set(FinReceivable::getUpdateBy, CURRENT_USER));
    }

    private String nextArNo() {
        return "AR" + LocalDate.now().format(DATE_FMT) + String.format("%04d", seq.getAndIncrement());
    }

    private FinReceivableVO toVO(FinReceivable r) {
        FinReceivableVO vo = new FinReceivableVO();
        vo.setId(r.getId());
        vo.setArNo(r.getArNo());
        vo.setInvoiceId(r.getInvoiceId());
        vo.setSourceDocNo(r.getSourceDocNo());
        vo.setCustomerId(r.getCustomerId());
        vo.setAmount(r.getAmount());
        vo.setReceivedAmount(r.getReceivedAmount() == null ? BigDecimal.ZERO : r.getReceivedAmount());
        vo.setDueDate(r.getDueDate());
        vo.setStatus(r.getStatus());
        vo.setBalanceAmount(vo.getAmount().subtract(vo.getReceivedAmount()));
        vo.setCreateTime(r.getCreateTime());
        vo.setUpdateTime(r.getUpdateTime());
        return vo;
    }
}
