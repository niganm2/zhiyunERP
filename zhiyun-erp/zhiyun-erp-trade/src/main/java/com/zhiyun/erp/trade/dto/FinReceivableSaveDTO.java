package com.zhiyun.erp.trade.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 应收单新增 / 修改入参。
 */
@Data
public class FinReceivableSaveDTO {

    /** 主键；新增时为空，修改时必填 */
    private Long id;

    /** 应收单号，新增必填 */
    private String arNo;

    /** 来源单号（销售单号） */
    private String sourceDocNo;

    /** 客户 ID */
    @NotNull(message = "客户不能为空")
    private Long customerId;

    /** 应收金额 */
    @NotNull(message = "应收金额不能为空")
    @DecimalMin(value = "0.01", message = "应收金额必须大于 0")
    @DecimalMax(value = "99999999999.99", message = "应收金额不能超过 99999999999.99")
    private BigDecimal amount;

    /** 到期日 */
    private LocalDate dueDate;

    /** 关联发票 ID */
    private Long invoiceId;
}
