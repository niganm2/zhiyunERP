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
 * 发票（erp_trade.fin_invoice）。
 * invoiceType 1 采购发票 / 2 销售发票；状态：0 草稿 / 1 待审核 / 2 已审核 / 3 已核销 / 4 已作废。
 */
@Data
@TableName("fin_invoice")
public class FinInvoice {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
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
