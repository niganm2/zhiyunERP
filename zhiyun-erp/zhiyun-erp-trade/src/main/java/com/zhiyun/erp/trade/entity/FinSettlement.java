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
 * 收付款单主表（erp_trade.fin_settlement）。
 * settleType 1 收款 / 2 付款；method BANK / CASH / OTHER。
 */
@Data
@TableName("fin_settlement")
public class FinSettlement {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 收付款单号，业务唯一，格式 SK + yyyyMMdd + 4 位流水 */
    private String settleNo;

    /** 结算类型：1 收款 / 2 付款 */
    private Integer settleType;

    /** 往来方 ID：收款为客户 ID，付款为供应商 ID */
    private Long partnerId;

    /** 结算日期 */
    private LocalDate settleDate;

    /** 结算金额 */
    private BigDecimal amount;

    /** 结算方式：BANK 银行 / CASH 现金 / OTHER 其他 */
    private String method;

    /** 状态：0 草稿 / 1 已确认 / 2 已核销 / 3 已作废 */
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
