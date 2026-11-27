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
 * 应付单（erp_trade.fin_payable）。
 * 状态：0 未付款 / 1 部分付款 / 2 已付清 / 3 已作废。
 */
@Data
@TableName("fin_payable")
public class FinPayable {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 应付单号，业务唯一，格式 AP + yyyyMMdd + 4 位流水 */
    private String apNo;

    /** 关联发票 ID，可为空 */
    private Long invoiceId;

    /** 来源单号（采购单号） */
    private String sourceDocNo;

    /** 供应商 ID */
    private Long supplierId;

    /** 应付金额 */
    private BigDecimal amount;

    /** 已付金额，默认 0 */
    private BigDecimal paidAmount;

    /** 到期日 */
    private LocalDate dueDate;

    /** 状态：0 未付款 / 1 部分付款 / 2 已付清 / 3 已作废 */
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
