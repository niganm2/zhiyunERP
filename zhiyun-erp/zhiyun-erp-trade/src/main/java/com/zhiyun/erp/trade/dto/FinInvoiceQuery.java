package com.zhiyun.erp.trade.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDate;

/**
 * 发票分页查询入参。
 */
@Data
public class FinInvoiceQuery {

    /** 关键字：发票号模糊匹配 */
    private String keyword;

    /** 发票类型：1 采购 / 2 销售 */
    private Integer invoiceType;

    /** 往来方 ID */
    private Long partnerId;

    /** 状态：0 草稿 / 1 待审核 / 2 已审核 / 3 已核销 / 4 已作废 */
    private Integer status;

    /** 开票日期起（含） */
    private LocalDate invoiceDateFrom;

    /** 开票日期止（含） */
    private LocalDate invoiceDateTo;

    /** 页码，从 1 开始 */
    @Min(value = 1, message = "页码最小为 1")
    private Integer pageNo = 1;

    /** 每页条数，上限 500 */
    @Min(value = 1, message = "每页条数最小为 1")
    @Max(value = 500, message = "每页条数最大为 500")
    private Integer pageSize = 10;
}
