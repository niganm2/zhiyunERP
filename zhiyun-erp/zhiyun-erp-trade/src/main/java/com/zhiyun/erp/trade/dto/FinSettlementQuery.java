package com.zhiyun.erp.trade.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDate;

/**
 * 收付款单分页查询入参。
 */
@Data
public class FinSettlementQuery {

    /** 关键字：单号模糊匹配 */
    private String keyword;

    /** 结算类型：1 收款 / 2 付款 */
    private Integer settleType;

    /** 往来方 ID */
    private Long partnerId;

    /** 结算方式：BANK / CASH / OTHER */
    private String method;

    /** 状态：0 草稿 / 1 已确认 / 2 已核销 / 3 已作废 */
    private Integer status;

    /** 结算日期起（含） */
    private LocalDate settleDateFrom;

    /** 结算日期止（含） */
    private LocalDate settleDateTo;

    /** 页码，从 1 开始 */
    @Min(value = 1, message = "页码最小为 1")
    private Integer pageNo = 1;

    /** 每页条数，上限 500 */
    @Min(value = 1, message = "每页条数最小为 1")
    @Max(value = 500, message = "每页条数最大为 500")
    private Integer pageSize = 10;
}
