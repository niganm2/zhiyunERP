package com.zhiyun.erp.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 应收单（erp_trade.fin_receivable）。
 * 状态：0 未收款 / 1 部分收款 / 2 已收清 / 3 已作废。
 */
@Data
@TableName("fin_receivable")
public class FinReceivable {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 应收单号，业务唯一，格式 AR + yyyyMMdd + 4 位流水 */
    private String arNo;

    /** 关联发票 ID，可为空 */
    private Long invoiceId;

    /** 来源单号（销售单号） */
    private String sourceDocNo;

    /** 客户 ID */
    private Long customerId;

    /** 应收金额 */
    private BigDecimal amount;

    /** 已收金额，默认 0 */
    private BigDecimal receivedAmount;

    /** 到期日 */
    private LocalDate dueDate;

    /** 状态：0 未收款 / 1 部分收款 / 2 已收清 / 3 已作废 */
    private Integer status;

    /** 逻辑删除标记：0 未删除 1 已删除 */
    @TableLogic
    private Integer deleted;

    /** 创建人 ID */
    private Long createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 ID */
    private Long updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
