package com.zhiyun.erp.trade.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 收付款单列表 / 详情出参。
 */
@Data
public class FinSettlementVO {

    /** 主键 */
    private Long id;

    /** 收付款单号 */
    private String settleNo;

    /** 结算类型：1 收款 / 2 付款 */
    private Integer settleType;

    /** 往来方 ID */
    private Long partnerId;

    /** 结算日期 */
    private LocalDate settleDate;

    /** 结算金额 */
    private BigDecimal amount;

    /** 结算方式：BANK / CASH / OTHER */
    private String method;

    /** 状态：0 草稿 / 1 已确认 / 2 已核销 / 3 已作废 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
