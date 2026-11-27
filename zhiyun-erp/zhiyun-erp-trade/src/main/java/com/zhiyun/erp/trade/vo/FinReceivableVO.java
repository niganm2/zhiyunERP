package com.zhiyun.erp.trade.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 应收单列表 / 详情出参。
 */
@Data
public class FinReceivableVO {

    /** 主键 */
    private Long id;

    /** 应收单号 */
    private String arNo;

    /** 关联发票 ID */
    private Long invoiceId;

    /** 来源单号（销售单号） */
    private String sourceDocNo;

    /** 客户 ID */
    private Long customerId;

    /** 应收金额 */
    private BigDecimal amount;

    /** 已收金额 */
    private BigDecimal receivedAmount;

    /** 到期日 */
    private LocalDate dueDate;

    /** 状态：0 未收款 / 1 部分收款 / 2 已收清 / 3 已作废 */
    private Integer status;

    /** 剩余待收金额 = amount - receivedAmount */
    private BigDecimal balanceAmount;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
