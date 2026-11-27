package com.zhiyun.erp.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.trade.dto.FinInvoiceQuery;
import com.zhiyun.erp.trade.dto.FinInvoiceSaveDTO;
import com.zhiyun.erp.trade.entity.FinInvoice;
import com.zhiyun.erp.trade.mapper.FinInvoiceMapper;
import com.zhiyun.erp.trade.vo.FinInvoiceVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;

/**
 * 发票服务：CRUD + 审核 + 作废。
 * 状态机：0 草稿 / 1 待审核 / 2 已审核 / 3 已核销 / 4 已作废。
 */
@Service
@RequiredArgsConstructor
public class FinInvoiceService {

    private static final int STATUS_DRAFT = 0;
    private static final int STATUS_PENDING = 1;
    private static final int STATUS_AUDITED = 2;
    private static final int STATUS_WRITTEN_OFF = 3;
    private static final int STATUS_VOID = 4;

    private static final Long CURRENT_USER = 0L;

    private final FinInvoiceMapper finInvoiceMapper;

    /**
     * 分页查询发票。
     */
    public PageResult<FinInvoiceVO> page(FinInvoiceQuery query) {
        Page<FinInvoice> page = new Page<>(query.getPageNo(), query.getPageSize());

        LambdaQueryWrapper<FinInvoice> wrapper = new LambdaQueryWrapper<FinInvoice>()
                .like(StringUtils.hasText(query.getKeyword()), FinInvoice::getInvoiceNo, query.getKeyword())
                .eq(query.getInvoiceType() != null, FinInvoice::getInvoiceType, query.getInvoiceType())
                .eq(query.getPartnerId() != null, FinInvoice::getPartnerId, query.getPartnerId())
                .eq(query.getStatus() != null, FinInvoice::getStatus, query.getStatus())
                .ge(query.getInvoiceDateFrom() != null, FinInvoice::getInvoiceDate, query.getInvoiceDateFrom())
                .le(query.getInvoiceDateTo() != null, FinInvoice::getInvoiceDate, query.getInvoiceDateTo())
                .orderByDesc(FinInvoice::getInvoiceDate)
                .orderByDesc(FinInvoice::getCreateTime);

        finInvoiceMapper.selectPage(page, wrapper);

        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(),
                page.getRecords().stream().map(this::toVO).toList());
    }

    /**
     * 查询发票详情。
     */
    public FinInvoiceVO getDetail(Long id) {
        FinInvoice inv = finInvoiceMapper.selectById(id);
        if (inv == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "发票不存在");
        }
        return toVO(inv);
    }

    /**
     * 新增发票：保存后状态为草稿。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(FinInvoiceSaveDTO dto) {
        FinInvoice inv = new FinInvoice();
        inv.setInvoiceNo(dto.getInvoiceNo() == null || dto.getInvoiceNo().isBlank()
                ? "INV-" + System.currentTimeMillis() : dto.getInvoiceNo());
        inv.setInvoiceType(dto.getInvoiceType());
        inv.setSourceDocNo(dto.getSourceDocNo());
        inv.setPartnerId(dto.getPartnerId());
        inv.setInvoiceDate(dto.getInvoiceDate());
        inv.setAmount(dto.getAmount());
        inv.setTaxAmount(dto.getTaxAmount() == null ? BigDecimal.ZERO : dto.getTaxAmount());
        if (dto.getTotalAmount() != null) {
            inv.setTotalAmount(dto.getTotalAmount());
        } else {
            inv.setTotalAmount(inv.getAmount().add(inv.getTaxAmount()));
        }
        inv.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        inv.setStatus(STATUS_DRAFT);
        inv.setCreateBy(CURRENT_USER);
        inv.setUpdateBy(CURRENT_USER);
        finInvoiceMapper.insert(inv);
        return inv.getId();
    }

    /**
     * 修改发票：草稿/待审核可改。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(FinInvoiceSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "发票 ID 不能为空");
        }
        FinInvoice existing = finInvoiceMapper.selectById(dto.getId());
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "发票不存在");
        }
        if (existing.getStatus() != STATUS_DRAFT && existing.getStatus() != STATUS_PENDING) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿或待审核状态可以修改");
        }

        BigDecimal taxAmount = dto.getTaxAmount() == null ? BigDecimal.ZERO : dto.getTaxAmount();
        BigDecimal totalAmount = dto.getTotalAmount() != null ? dto.getTotalAmount()
                : dto.getAmount().add(taxAmount);

        int rows = finInvoiceMapper.update(null, new LambdaUpdateWrapper<FinInvoice>()
                .eq(FinInvoice::getId, dto.getId())
                .in(FinInvoice::getStatus, STATUS_DRAFT, STATUS_PENDING)
                .set(FinInvoice::getInvoiceType, dto.getInvoiceType())
                .set(FinInvoice::getSourceDocNo, dto.getSourceDocNo())
                .set(FinInvoice::getPartnerId, dto.getPartnerId())
                .set(FinInvoice::getInvoiceDate, dto.getInvoiceDate())
                .set(FinInvoice::getAmount, dto.getAmount())
                .set(FinInvoice::getTaxAmount, taxAmount)
                .set(FinInvoice::getTotalAmount, totalAmount)
                .set(FinInvoice::getRemark, dto.getRemark() == null ? "" : dto.getRemark())
                .set(FinInvoice::getUpdateBy, CURRENT_USER));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "状态已变化，请刷新后重试");
        }
    }

    /**
     * 审核发票：草稿/待审核 → 已审核。
     */
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id) {
        FinInvoice inv = finInvoiceMapper.selectById(id);
        if (inv == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "发票不存在");
        }
        if (inv.getStatus() != STATUS_DRAFT && inv.getStatus() != STATUS_PENDING) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿或待审核状态可以审核");
        }
        int rows = finInvoiceMapper.update(null, new LambdaUpdateWrapper<FinInvoice>()
                .eq(FinInvoice::getId, id)
                .in(FinInvoice::getStatus, STATUS_DRAFT, STATUS_PENDING)
                .set(FinInvoice::getStatus, STATUS_AUDITED)
                .set(FinInvoice::getUpdateBy, CURRENT_USER));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "状态已变化，请刷新后重试");
        }
    }

    /**
     * 作废发票：草稿/待审核/已审核 可作废，已核销不可。
     */
    @Transactional(rollbackFor = Exception.class)
    public void voided(Long id) {
        FinInvoice inv = finInvoiceMapper.selectById(id);
        if (inv == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "发票不存在");
        }
        if (inv.getStatus() == STATUS_WRITTEN_OFF) {
            throw new BusinessException(ResultCode.CONFLICT, "已核销的发票不能作废");
        }
        if (inv.getStatus() == STATUS_VOID) {
            return;
        }
        int rows = finInvoiceMapper.update(null, new LambdaUpdateWrapper<FinInvoice>()
                .eq(FinInvoice::getId, id)
                .in(FinInvoice::getStatus, STATUS_DRAFT, STATUS_PENDING, STATUS_AUDITED)
                .set(FinInvoice::getStatus, STATUS_VOID)
                .set(FinInvoice::getUpdateBy, CURRENT_USER));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "状态已变化，请刷新后重试");
        }
    }

    /**
     * 删除发票：只有草稿可删。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        FinInvoice inv = finInvoiceMapper.selectById(id);
        if (inv == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "发票不存在");
        }
        if (inv.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿可以删除");
        }
        finInvoiceMapper.deleteById(id);
    }

    private FinInvoiceVO toVO(FinInvoice inv) {
        FinInvoiceVO vo = new FinInvoiceVO();
        vo.setId(inv.getId());
        vo.setInvoiceNo(inv.getInvoiceNo());
        vo.setInvoiceType(inv.getInvoiceType());
        vo.setSourceDocNo(inv.getSourceDocNo());
        vo.setPartnerId(inv.getPartnerId());
        vo.setInvoiceDate(inv.getInvoiceDate());
        vo.setAmount(inv.getAmount());
        vo.setTaxAmount(inv.getTaxAmount());
        vo.setTotalAmount(inv.getTotalAmount());
        vo.setStatus(inv.getStatus());
        vo.setRemark(inv.getRemark());
        vo.setCreateTime(inv.getCreateTime());
        vo.setUpdateTime(inv.getUpdateTime());
        return vo;
    }
}
