package com.zhiyun.erp.trade.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 收付款单新增 / 修改入参。
 */
@Data
public class FinSettlementSaveDTO {

    /** 主键；新增时为空，修改时必填 */
    private Long id;

    /** 结算类型：1 收款 / 2 付款 */
    @NotNull(message = "结算类型不能为空")
    private Integer settleType;

    /** 往来方 ID */
    @NotNull(message = "往来方不能为空")
    private Long partnerId;

    /** 结算日期 */
    @NotNull(message = "结算日期不能为空")
    private LocalDate settleDate;

    /** 结算金额，必须大于 0 */
    @NotNull(message = "结算金额不能为空")
    @DecimalMin(value = "0.01", message = "结算金额必须大于 0")
    @DecimalMax(value = "99999999999.99", message = "结算金额不能超过 99999999999.99")
    private BigDecimal amount;

    /** 结算方式：BANK / CASH / OTHER，默认 BANK */
    private String method = "BANK";

    /** 备注 */
    @Size(max = 255, message = "备注不能超过 255 个字符")
    private String remark;
}
