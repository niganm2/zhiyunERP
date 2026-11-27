package com.zhiyun.erp.trade.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 发票新增 / 修改入参。
 */
@Data
public class FinInvoiceSaveDTO {

    /** 主键；新增时为空，修改时必填 */
    private Long id;

    /** 发票号 */
    private String invoiceNo;

    /** 发票类型：1 采购 / 2 销售 */
    @NotNull(message = "发票类型不能为空")
    private Integer invoiceType;

    /** 来源单号 */
    private String sourceDocNo;

    /** 往来方 ID */
    @NotNull(message = "往来方不能为空")
    private Long partnerId;

    /** 开票日期 */
    @NotNull(message = "开票日期不能为空")
    private LocalDate invoiceDate;

    /** 金额（不含税） */
    @NotNull(message = "金额不能为空")
    @DecimalMin(value = "0.01", message = "金额必须大于 0")
    @DecimalMax(value = "99999999999.99", message = "金额不能超过 99999999999.99")
    private BigDecimal amount;

    /** 税额 */
    private BigDecimal taxAmount;

    /** 价税合计；不传则后端按 amount + taxAmount 计算 */
    private BigDecimal totalAmount;

    /** 备注 */
    @Size(max = 255, message = "备注不能超过 255 个字符")
    private String remark;
}
