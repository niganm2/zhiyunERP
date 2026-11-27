package com.zhiyun.erp.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.trade.dto.FinSettlementQuery;
import com.zhiyun.erp.trade.dto.FinSettlementSaveDTO;
import com.zhiyun.erp.trade.entity.FinSettlement;
import com.zhiyun.erp.trade.mapper.FinSettlementMapper;
import com.zhiyun.erp.trade.vo.FinSettlementVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 收付款单服务：单号生成、状态机流转。
 * 状态机：0 草稿 → 1 已确认 → 2 已核销；0/1 可作废为 3。
 * 只有草稿允许修改和删除；已核销不可作废。
 */
@Service
@RequiredArgsConstructor
public class FinSettlementService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    /** 草稿：可编辑、可确认、可作废、可删除 */
    private static final int STATUS_DRAFT = 0;
    /** 已确认：可核销、可作废 */
    private static final int STATUS_CONFIRMED = 1;
    /** 已核销：终态，不可作废 */
    private static final int STATUS_WRITTEN_OFF = 2;
    /** 已作废：终态 */
    private static final int STATUS_VOID = 3;

    /** 收款：对应核销应收 */
    public static final int TYPE_RECEIVE = 1;
    /** 付款：对应核销应付 */
    public static final int TYPE_PAY = 2;

    /** 当前用户占位 */
    private static final Long CURRENT_USER = 0L;

    /** 本地序列，简历项目无需 Redis INCR */
    private final AtomicLong seq = new AtomicLong(1);

    private final FinSettlementMapper finSettlementMapper;

    /**
     * 分页查询收付款单。
     */
    public PageResult<FinSettlementVO> page(FinSettlementQuery query) {
        Page<FinSettlement> page = new Page<>(query.getPageNo(), query.getPageSize());

        LambdaQueryWrapper<FinSettlement> wrapper = new LambdaQueryWrapper<FinSettlement>()
                .like(StringUtils.hasText(query.getKeyword()), FinSettlement::getSettleNo, query.getKeyword())
                .eq(query.getSettleType() != null, FinSettlement::getSettleType, query.getSettleType())
                .eq(query.getPartnerId() != null, FinSettlement::getPartnerId, query.getPartnerId())
                .eq(StringUtils.hasText(query.getMethod()), FinSettlement::getMethod, query.getMethod())
                .eq(query.getStatus() != null, FinSettlement::getStatus, query.getStatus())
                .ge(query.getSettleDateFrom() != null, FinSettlement::getSettleDate, query.getSettleDateFrom())
                .le(query.getSettleDateTo() != null, FinSettlement::getSettleDate, query.getSettleDateTo())
                .orderByDesc(FinSettlement::getSettleDate)
                .orderByDesc(FinSettlement::getCreateTime);

        finSettlementMapper.selectPage(page, wrapper);

        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(),
                page.getRecords().stream().map(this::toVO).toList());
    }

    /**
     * 查询收付款单详情。
     */
    public FinSettlementVO getDetail(Long id) {
        FinSettlement s = finSettlementMapper.selectById(id);
        if (s == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "收付款单不存在");
        }
        return toVO(s);
    }

    /**
     * 新增收付款单草稿：生成单号，插入。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(FinSettlementSaveDTO dto) {
        validateSettleType(dto.getSettleType());
        FinSettlement s = new FinSettlement();
        s.setSettleNo(nextSettleNo());
        s.setSettleType(dto.getSettleType());
        s.setPartnerId(dto.getPartnerId());
        s.setSettleDate(dto.getSettleDate());
        s.setAmount(dto.getAmount());
        s.setMethod(dto.getMethod() == null ? "BANK" : dto.getMethod());
        s.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        s.setStatus(STATUS_DRAFT);
        s.setCreateBy(CURRENT_USER);
        s.setUpdateBy(CURRENT_USER);
        finSettlementMapper.insert(s);
        return s.getId();
    }

    /**
     * 修改收付款单：只有草稿可改，settleNo 不可改。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(FinSettlementSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "收付款单 ID 不能为空");
        }
        FinSettlement existing = finSettlementMapper.selectById(dto.getId());
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "收付款单不存在");
        }
        if (existing.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以修改");
        }
        validateSettleType(dto.getSettleType());

        int rows = finSettlementMapper.update(null, new LambdaUpdateWrapper<FinSettlement>()
                .eq(FinSettlement::getId, dto.getId())
                .eq(FinSettlement::getStatus, STATUS_DRAFT)
                .set(FinSettlement::getSettleType, dto.getSettleType())
                .set(FinSettlement::getPartnerId, dto.getPartnerId())
                .set(FinSettlement::getSettleDate, dto.getSettleDate())
                .set(FinSettlement::getAmount, dto.getAmount())
                .set(FinSettlement::getMethod, dto.getMethod() == null ? "BANK" : dto.getMethod())
                .set(FinSettlement::getRemark, dto.getRemark() == null ? "" : dto.getRemark())
                .set(FinSettlement::getUpdateBy, CURRENT_USER));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "状态已变化，请刷新后重试");
        }
    }

    /**
     * 确认收付款单：0 → 1。已核销（2）不能再确认。
     */
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long id) {
        FinSettlement s = finSettlementMapper.selectById(id);
        if (s == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "收付款单不存在");
        }
        if (s.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿可以确认");
        }
        if (s.getAmount() == null || s.getAmount().compareTo(java.math.BigDecimal.ZERO) <= 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "结算金额必须大于 0");
        }
        if (s.getPartnerId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "往来方不能为空");
        }
        validateSettleType(s.getSettleType());

        int rows = finSettlementMapper.update(null, new LambdaUpdateWrapper<FinSettlement>()
                .eq(FinSettlement::getId, id)
                .eq(FinSettlement::getStatus, STATUS_DRAFT)
                .set(FinSettlement::getStatus, STATUS_CONFIRMED)
                .set(FinSettlement::getUpdateBy, CURRENT_USER));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "状态已变化，请刷新后重试");
        }
    }

    /**
     * 作废收付款单：0/1 → 3。已核销（2）不能作废。
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id) {
        FinSettlement s = finSettlementMapper.selectById(id);
        if (s == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "收付款单不存在");
        }
        if (s.getStatus() == STATUS_WRITTEN_OFF) {
            throw new BusinessException(ResultCode.CONFLICT, "已核销的单据不能作废");
        }
        if (s.getStatus() == STATUS_VOID) {
            return;
        }
        int rows = finSettlementMapper.update(null, new LambdaUpdateWrapper<FinSettlement>()
                .eq(FinSettlement::getId, id)
                .in(FinSettlement::getStatus, STATUS_DRAFT, STATUS_CONFIRMED)
                .set(FinSettlement::getStatus, STATUS_VOID)
                .set(FinSettlement::getUpdateBy, CURRENT_USER));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "状态已变化，请刷新后重试");
        }
    }

    /**
     * 删除收付款单：只有草稿可删，逻辑删除。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        FinSettlement s = finSettlementMapper.selectById(id);
        if (s == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "收付款单不存在");
        }
        if (s.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿可以删除");
        }
        finSettlementMapper.deleteById(id);
    }

    /**
     * 核销成功后更新结算单状态为已核销，内部调用。
     */
    int markWrittenOff(Long id) {
        return finSettlementMapper.update(null, new LambdaUpdateWrapper<FinSettlement>()
                .eq(FinSettlement::getId, id)
                .eq(FinSettlement::getStatus, STATUS_CONFIRMED)
                .set(FinSettlement::getStatus, STATUS_WRITTEN_OFF)
                .set(FinSettlement::getUpdateBy, CURRENT_USER));
    }

    /**
     * 反核销成功后回退结算单状态为已确认，内部调用。
     */
    int markConfirmed(Long id) {
        return finSettlementMapper.update(null, new LambdaUpdateWrapper<FinSettlement>()
                .eq(FinSettlement::getId, id)
                .eq(FinSettlement::getStatus, STATUS_WRITTEN_OFF)
                .set(FinSettlement::getStatus, STATUS_CONFIRMED)
                .set(FinSettlement::getUpdateBy, CURRENT_USER));
    }

    /**
     * 根据 ID 查询，给 WriteOffService 用。
     */
    public FinSettlement getById(Long id) {
        return finSettlementMapper.selectById(id);
    }

    private void validateSettleType(Integer settleType) {
        if (settleType == null || (settleType != TYPE_RECEIVE && settleType != TYPE_PAY)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "结算类型必须为 1(收款) 或 2(付款)");
        }
    }

    private String nextSettleNo() {
        return "SK" + LocalDate.now().format(DATE_FMT) + String.format("%04d", seq.getAndIncrement());
    }

    private FinSettlementVO toVO(FinSettlement s) {
        FinSettlementVO vo = new FinSettlementVO();
        vo.setId(s.getId());
        vo.setSettleNo(s.getSettleNo());
        vo.setSettleType(s.getSettleType());
        vo.setPartnerId(s.getPartnerId());
        vo.setSettleDate(s.getSettleDate());
        vo.setAmount(s.getAmount());
        vo.setMethod(s.getMethod());
        vo.setStatus(s.getStatus());
        vo.setRemark(s.getRemark());
        vo.setCreateTime(s.getCreateTime());
        vo.setUpdateTime(s.getUpdateTime());
        return vo;
    }
}
