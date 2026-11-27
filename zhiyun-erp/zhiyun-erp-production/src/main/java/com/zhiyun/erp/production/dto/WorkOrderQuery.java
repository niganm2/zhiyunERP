package com.zhiyun.erp.production.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDate;

/**
 * 生产工单分页查询入参。
 */
@Data
public class WorkOrderQuery {

    /** 关键字：工单号模糊匹配 */
    private String keyword;

    /** 产出物料 ID，精确匹配 */
    private Long materialId;

    /** 状态：0 草稿 / 1 已下达 / 2 生产中 / 3 已完工 / 4 已关闭 */
    private Integer status;

    /** 计划开工日期起（含） */
    private LocalDate dateFrom;

    /** 计划开工日期止（含） */
    private LocalDate dateTo;

    /** 页码，从 1 开始 */
    @Min(value = 1, message = "页码最小为 1")
    private Integer pageNo = 1;

    /** 每页条数，上限 500 */
    @Min(value = 1, message = "每页条数最小为 1")
    @Max(value = 500, message = "每页条数最大为 500")
    private Integer pageSize = 10;
}
