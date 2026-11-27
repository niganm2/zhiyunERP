package com.zhiyun.erp.trade.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDate;

/**
 * 核销分页查询入参。
 */
@Data
public class FinWriteOffQuery {

    /** 关键字：核销单号模糊匹配 */
    private String keyword;

    /** 结算单 ID */
    private Long settleId;

    /** 核销对象类型：1 应收 / 2 应付 */
    private Integer targetType;

    /** 往来方 ID */
    private Long partnerId;

    /** 状态：1 已核销 / 2 已反核销 */
    private Integer status;

    /** 核销日期起（含） */
    private LocalDate writeOffDateFrom;

    /** 核销日期止（含） */
    private LocalDate writeOffDateTo;

    /** 页码，从 1 开始 */
    @Min(value = 1, message = "页码最小为 1")
    private Integer pageNo = 1;

    /** 每页条数，上限 500 */
    @Min(value = 1, message = "每页条数最小为 1")
    @Max(value = 500, message = "每页条数最大为 500")
    private Integer pageSize = 10;
}
