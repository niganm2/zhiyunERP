package com.zhiyun.erp.trade.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 核销明细入参。targetId 为应收单或应付单主键。
 */
@Data
public class FinWriteOffLineItem {

    /** 核销对象 ID：应收单 ID 或 应付单 ID */
    @NotNull(message = "核销对象不能为空")
    private Long targetId;

    /** 本次核销金额 */
    @NotNull(message = "核销金额不能为空")
    @DecimalMin(value = "0.01", message = "核销金额必须大于 0")
    @DecimalMax(value = "99999999999.99", message = "核销金额不能超过 99999999999.99")
    private BigDecimal amount;
}
