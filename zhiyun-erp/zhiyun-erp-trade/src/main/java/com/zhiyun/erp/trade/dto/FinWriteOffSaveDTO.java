package com.zhiyun.erp.trade.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 核销主表入参。反核销时 id 填原 writeOffId。
 */
@Data
public class FinWriteOffSaveDTO {

    /** 主键；反核销时传原核销单 ID，新增时为空 */
    private Long id;

    /** 结算单 ID */
    @NotNull(message = "结算单不能为空")
    private Long settleId;

    /** 核销对象类型：1 应收 / 2 应付 */
    @NotNull(message = "核销对象类型不能为空")
    private Integer targetType;

    /** 往来方 ID */
    @NotNull(message = "往来方不能为空")
    private Long partnerId;

    /** 核销日期 */
    @NotNull(message = "核销日期不能为空")
    private LocalDate writeOffDate;

    /** 核销总金额 */
    @NotNull(message = "核销金额不能为空")
    @DecimalMin(value = "0.01", message = "核销金额必须大于 0")
    @DecimalMax(value = "99999999999.99", message = "核销金额不能超过 99999999999.99")
    private BigDecimal amount;

    /** 核销明细 */
    @NotEmpty(message = "核销明细不能为空")
    @Valid
    private List<FinWriteOffLineItem> lines;
}
