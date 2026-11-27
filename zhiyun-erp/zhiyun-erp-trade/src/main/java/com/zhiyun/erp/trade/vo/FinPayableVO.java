package com.zhiyun.erp.trade.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 应付单列表 / 详情出参。
 */
@Data
public class FinPayableVO {

    /** 主键 */
    private Long id;

    /** 应付单号 */
    private String apNo;

    /** 关联发票 ID */
    private Long invoiceId;

    /** 来源单号（采购单号） */
    private String sourceDocNo;

    /** 供应商 ID */
    private Long supplierId;

    /** 应付金额 */
    private BigDecimal amount;

    /** 已付金额 */
    private BigDecimal paidAmount;

    /** 到期日 */
    private LocalDate dueDate;

    /** 状态：0 未付款 / 1 部分付款 / 2 已付清 / 3 已作废 */
    private Integer status;

    /** 剩余待付金额 = amount - paidAmount */
    private BigDecimal balanceAmount;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
