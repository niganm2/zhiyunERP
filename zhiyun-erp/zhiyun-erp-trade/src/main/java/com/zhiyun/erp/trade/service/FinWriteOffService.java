package com.zhiyun.erp.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.trade.dto.FinWriteOffLineItem;
import com.zhiyun.erp.trade.dto.FinWriteOffQuery;
import com.zhiyun.erp.trade.dto.FinWriteOffSaveDTO;
import com.zhiyun.erp.trade.entity.FinReceivable;
import com.zhiyun.erp.trade.entity.FinSettlement;
import com.zhiyun.erp.trade.entity.FinWriteOff;
import com.zhiyun.erp.trade.entity.FinWriteOffLine;
import com.zhiyun.erp.trade.entity.FinPayable;
import com.zhiyun.erp.trade.mapper.FinWriteOffLineMapper;
import com.zhiyun.erp.trade.mapper.FinWriteOffMapper;
import com.zhiyun.erp.trade.vo.FinWriteOffLineVO;
import com.zhiyun.erp.trade.vo.FinWriteOffVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 核销服务：核心链路。
 * 收款核销应收、付款核销应付；结算单需已确认。
 * 核销后：应收/应付已收/已付金额累加、结算单状态置已核销。
 * 反核销：物理删除核销主表+明细、回退应收/应付余额、结算单回退为已确认。
 */
@Service
@RequiredArgsConstructor
public class FinWriteOffService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    /** 核销对象类型 */
    public static final int TARGET_RECEIVABLE = 1;
    public static final int TARGET_PAYABLE = 2;

    /** 核销状态 */
    public static final int STATUS_WRITTEN_OFF = 1;
    public static final int STATUS_REVERSED = 2;

    private static final Long CURRENT_USER = 0L;

    private final AtomicLong seq = new AtomicLong(1);

    private final FinWriteOffMapper finWriteOffMapper;
    private final FinWriteOffLineMapper finWriteOffLineMapper;
    private final FinSettlementService finSettlementService;
    private final FinReceivableService finReceivableService;
    private final FinPayableService finPayableService;

    /**
     * 分页查询核销单。
     */
    public PageResult<FinWriteOffVO> page(FinWriteOffQuery query) {
        Page<FinWriteOff> page = new Page<>(query.getPageNo(), query.getPageSize());

        LambdaQueryWrapper<FinWriteOff> wrapper = new LambdaQueryWrapper<FinWriteOff>()
                .like(StringUtils.hasText(query.getKeyword()), FinWriteOff::getWriteOffNo, query.getKeyword())
                .eq(query.getSettleId() != null, FinWriteOff::getSettleId, query.getSettleId())
                .eq(query.getTargetType() != null, FinWriteOff::getTargetType, query.getTargetType())
                .eq(query.getPartnerId() != null, FinWriteOff::getPartnerId, query.getPartnerId())
                .eq(query.getStatus() != null, FinWriteOff::getStatus, query.getStatus())
                .ge(query.getWriteOffDateFrom() != null, FinWriteOff::getWriteOffDate, query.getWriteOffDateFrom())
                .le(query.getWriteOffDateTo() != null, FinWriteOff::getWriteOffDate, query.getWriteOffDateTo())
                .orderByDesc(FinWriteOff::getWriteOffDate)
                .orderByDesc(FinWriteOff::getCreateTime);

        finWriteOffMapper.selectPage(page, wrapper);

        List<FinWriteOff> records = page.getRecords();
        if (records.isEmpty()) {
            return PageResult.of(0, page.getCurrent(), page.getSize(), List.of());
        }

        // 批量查结算单号
        List<Long> settleIds = records.stream().map(FinWriteOff::getSettleId).distinct().toList();
        Map<Long, FinSettlement> settleMap = settleIds.stream()
                .map(id -> finSettlementService.getById(id))
                .filter(s -> s != null)
                .collect(Collectors.toMap(FinSettlement::getId, Function.identity(), (a, b) -> a));

        List<FinWriteOffVO> vos = records.stream()
                .map(wo -> toVO(wo, settleMap))
                .toList();

        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), vos);
    }

    /**
     * 查询核销详情：主表 + 明细行（含应收/应付单号）。
     */
    public FinWriteOffVO getDetail(Long id) {
        FinWriteOff wo = finWriteOffMapper.selectById(id);
        if (wo == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "核销单不存在");
        }
        FinSettlement settle = finSettlementService.getById(wo.getSettleId());

        FinWriteOffVO vo = toVO(wo, settle == null ? Map.of() : Map.of(settle.getId(), settle));

        List<FinWriteOffLine> lines = finWriteOffLineMapper.selectList(new LambdaQueryWrapper<FinWriteOffLine>()
                .eq(FinWriteOffLine::getWriteOffId, id)
                .orderByAsc(FinWriteOffLine::getLineNo));

        if (lines.isEmpty()) {
            vo.setLines(List.of());
            return vo;
        }

        // 批量查 targetNo
        List<Long> targetIds = lines.stream().map(FinWriteOffLine::getTargetId).distinct().toList();
        Map<Long, String> targetNoMap;
        if (wo.getTargetType() == TARGET_RECEIVABLE) {
            targetNoMap = targetIds.stream()
                    .map(tid -> finReceivableService.getById(tid))
                    .filter(r -> r != null)
                    .collect(Collectors.toMap(FinReceivable::getId, FinReceivable::getArNo, (a, b) -> a));
        } else if (wo.getTargetType() == TARGET_PAYABLE) {
            targetNoMap = targetIds.stream()
                    .map(tid -> finPayableService.getById(tid))
                    .filter(p -> p != null)
                    .collect(Collectors.toMap(FinPayable::getId, FinPayable::getApNo, (a, b) -> a));
        } else {
            targetNoMap = Map.of();
        }

        vo.setLines(lines.stream().map(line -> {
            FinWriteOffLineVO lvo = new FinWriteOffLineVO();
            lvo.setId(line.getId());
            lvo.setTargetId(line.getTargetId());
            lvo.setTargetNo(targetNoMap.get(line.getTargetId()));
            lvo.setAmount(line.getAmount());
            lvo.setLineNo(line.getLineNo());
            return lvo;
        }).toList());
        return vo;
    }

    /**
     * 执行核销。
     * 1. 校验结算单存在且已确认、settleType 与 targetType 匹配
     * 2. 校验每条 targetId 存在、未作废、剩余余额 >= 本次金额、SUM(line.amount) == dto.amount
     * 3. 事务内：insert 主表 + 明细；累加应收/应付余额；结算单置已核销
     */
    @Transactional(rollbackFor = Exception.class)
    public Long writeOff(FinWriteOffSaveDTO dto) {
        // 1. 校验结算单
        FinSettlement settle = finSettlementService.getById(dto.getSettleId());
        if (settle == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "结算单不存在");
        }
        if (settle.getStatus() != 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "结算单未确认，无法核销");
        }
        // settleType 1(收款) ↔ targetType 1(应收); settleType 2(付款) ↔ targetType 2(应付)
        if (!targetTypeMatches(dto.getTargetType(), settle.getSettleType())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "结算单类型与核销对象类型不匹配：收款核销应收、付款核销应付");
        }
        if (settle.getPartnerId() != null && !settle.getPartnerId().equals(dto.getPartnerId())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "结算单往来方与核销单不一致");
        }

        List<FinWriteOffLineItem> lineItems = dto.getLines();
        if (lineItems == null || lineItems.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "核销明细不能为空");
        }

        // 2. 校验每条明细 targetId 存在、剩余余额 >= 本次金额
        BigDecimal sumAmount = BigDecimal.ZERO;
        for (FinWriteOffLineItem item : lineItems) {
            sumAmount = sumAmount.add(item.getAmount());
            validateLine(item, dto.getTargetType());
        }
        if (sumAmount.compareTo(dto.getAmount()) != 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "明细金额合计 " + sumAmount + " 与核销单金额 " + dto.getAmount() + " 不一致");
        }
        if (sumAmount.compareTo(settle.getAmount()) > 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "核销金额 " + sumAmount + " 超过结算单金额 " + settle.getAmount());
        }

        // 3. 生成单号 + 插入
        FinWriteOff wo = new FinWriteOff();
        wo.setWriteOffNo(nextWriteOffNo());
        wo.setSettleId(dto.getSettleId());
        wo.setTargetType(dto.getTargetType());
        wo.setPartnerId(dto.getPartnerId());
        wo.setAmount(dto.getAmount());
        wo.setWriteOffDate(dto.getWriteOffDate());
        wo.setStatus(STATUS_WRITTEN_OFF);
        wo.setCreateBy(CURRENT_USER);
        wo.setUpdateBy(CURRENT_USER);
        finWriteOffMapper.insert(wo);

        // 明细
        int lineNo = 1;
        for (FinWriteOffLineItem item : lineItems) {
            FinWriteOffLine line = new FinWriteOffLine();
            line.setWriteOffId(wo.getId());
            line.setTargetId(item.getTargetId());
            line.setAmount(item.getAmount());
            line.setLineNo(lineNo++);
            finWriteOffLineMapper.insert(line);
        }

        // 4. 更新应收/应付余额和状态
        for (FinWriteOffLineItem item : lineItems) {
            if (dto.getTargetType() == TARGET_RECEIVABLE) {
                finReceivableService.applyReceive(item.getTargetId(), item.getAmount());
            } else if (dto.getTargetType() == TARGET_PAYABLE) {
                finPayableService.applyPay(item.getTargetId(), item.getAmount());
            }
        }

        // 5. 结算单置已核销
        int rows = finSettlementService.markWrittenOff(settle.getId());
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "结算单状态已变化，请刷新后重试");
        }

        return wo.getId();
    }

    /**
     * 反核销：物理删除核销主表 + 明细，回退应收/应付余额，结算单回退为已确认。
     */
    @Transactional(rollbackFor = Exception.class)
    public void reverse(Long id) {
        FinWriteOff wo = finWriteOffMapper.selectById(id);
        if (wo == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "核销单不存在");
        }
        if (wo.getStatus() == STATUS_REVERSED) {
            return;
        }

        List<FinWriteOffLine> lines = finWriteOffLineMapper.selectList(new LambdaQueryWrapper<FinWriteOffLine>()
                .eq(FinWriteOffLine::getWriteOffId, id));

        // 回退应收/应付
        for (FinWriteOffLine line : lines) {
            if (wo.getTargetType() == TARGET_RECEIVABLE) {
                finReceivableService.rollbackReceive(line.getTargetId(), line.getAmount());
            } else if (wo.getTargetType() == TARGET_PAYABLE) {
                finPayableService.rollbackPay(line.getTargetId(), line.getAmount());
            }
        }

        // 物理删明细
        finWriteOffLineMapper.delete(new LambdaQueryWrapper<FinWriteOffLine>()
                .eq(FinWriteOffLine::getWriteOffId, id));

        // 结算单回退为已确认
        int rows = finSettlementService.markConfirmed(wo.getSettleId());
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "结算单状态已变化，请刷新后重试");
        }

        // 物理删主表（无 @TableLogic）
        finWriteOffMapper.deleteById(id);
    }

    /**
     * 校验明细：targetId 存在、未作废、剩余余额 >= 本次金额。
     */
    private void validateLine(FinWriteOffLineItem item, Integer targetType) {
        if (targetType == TARGET_RECEIVABLE) {
            FinReceivable r = finReceivableService.getById(item.getTargetId());
            if (r == null) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "应收单不存在：" + item.getTargetId());
            }
            if (r.getStatus() == FinReceivableService.STATUS_VOID) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "应收单已作废：" + r.getArNo());
            }
            BigDecimal balance = r.getAmount().subtract(
                    r.getReceivedAmount() == null ? BigDecimal.ZERO : r.getReceivedAmount());
            if (item.getAmount().compareTo(balance) > 0) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "应收单 " + r.getArNo() + " 剩余 " + balance + "，本次核销 " + item.getAmount() + " 超限");
            }
        } else if (targetType == TARGET_PAYABLE) {
            FinPayable p = finPayableService.getById(item.getTargetId());
            if (p == null) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "应付单不存在：" + item.getTargetId());
            }
            if (p.getStatus() == FinPayableService.STATUS_VOID) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "应付单已作废：" + p.getApNo());
            }
            BigDecimal balance = p.getAmount().subtract(
                    p.getPaidAmount() == null ? BigDecimal.ZERO : p.getPaidAmount());
            if (item.getAmount().compareTo(balance) > 0) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "应付单 " + p.getApNo() + " 剩余 " + balance + "，本次核销 " + item.getAmount() + " 超限");
            }
        } else {
            throw new BusinessException(ResultCode.BAD_REQUEST, "核销对象类型必须为 1(应收) 或 2(应付)");
        }
    }

    private boolean targetTypeMatches(Integer targetType, Integer settleType) {
        if (targetType == null || settleType == null) return false;
        // 收款结算 → 应收核销；付款结算 → 应付核销
        return targetType.equals(settleType);
    }

    private String nextWriteOffNo() {
        return "HX" + LocalDate.now().format(DATE_FMT) + String.format("%04d", seq.getAndIncrement());
    }

    private FinWriteOffVO toVO(FinWriteOff wo, Map<Long, FinSettlement> settleMap) {
        FinWriteOffVO vo = new FinWriteOffVO();
        vo.setId(wo.getId());
        vo.setWriteOffNo(wo.getWriteOffNo());
        vo.setSettleId(wo.getSettleId());
        vo.setTargetType(wo.getTargetType());
        vo.setPartnerId(wo.getPartnerId());
        vo.setAmount(wo.getAmount());
        vo.setWriteOffDate(wo.getWriteOffDate());
        vo.setStatus(wo.getStatus());
        vo.setCreateTime(wo.getCreateTime());
        vo.setUpdateTime(wo.getUpdateTime());
        FinSettlement s = settleMap.get(wo.getSettleId());
        if (s != null) {
            vo.setSettleNo(s.getSettleNo());
        }
        return vo;
    }
}
