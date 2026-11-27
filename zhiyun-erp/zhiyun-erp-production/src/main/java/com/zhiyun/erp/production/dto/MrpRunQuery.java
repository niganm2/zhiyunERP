package com.zhiyun.erp.production.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDate;

/**
 * MRP 运算历史分页查询入参。
 */
@Data
public class MrpRunQuery {

    /** 关键字：运算单号模糊匹配 */
    private String keyword;

    /** 运算日期起（含） */
    private LocalDate dateFrom;

    /** 运算日期止（含） */
    private LocalDate dateTo;

    /** 页码，从 1 开始 */
    @Min(value = 1, message = "页码最小为 1")
    private Integer pageNo = 1;

    /** 每页条数，上限 500 */
    @Min(value = 1, message = "每页条数最小为 1")
    @Max(value = 500, message = "每页条数最大为 500")
    private Integer pageSize = 10;
}
