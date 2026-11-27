package com.zhiyun.erp.trade.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 发票列表 / 详情出参。
 */
@Data
public class FinInvoiceVO {

    /** 主键 */
    private Long id;

    /** 发票号 */
    private String invoiceNo;

    /** 发票类型：1 采购 / 2 销售 */
    private Integer invoiceType;

    /** 来源单号 */
    private String sourceDocNo;

    /** 往来方 ID */
    private Long partnerId;

    /** 开票日期 */
    private LocalDate invoiceDate;

    /** 金额（不含税） */
    private BigDecimal amount;

    /** 税额 */
    private BigDecimal taxAmount;

    /** 价税合计 */
    private BigDecimal totalAmount;

    /** 状态：0 草稿 / 1 待审核 / 2 已审核 / 3 已核销 / 4 已作废 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
