package com.zhiyun.erp.trade.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDate;

/**
 * 采购入库单分页查询入参。
 */
@Data
public class PurInboundQuery {

    /** 关键字：入库单号模糊匹配 */
    private String keyword;

    /** 供应商 ID，精确匹配 */
    private Long supplierId;

    /** 收货仓库 ID，精确匹配 */
    private Long warehouseId;

    /** 状态：0 草稿 / 1 已入库 */
    private Integer status;

    /** 入库日期起（含），用于按日期区间筛选 */
    private LocalDate dateFrom;

    /** 入库日期止（含） */
    private LocalDate dateTo;

    /** 页码，从 1 开始 */
    @Min(value = 1, message = "页码最小为 1")
    private Integer pageNo = 1;

    /** 每页条数，上限 500 */
    @Min(value = 1, message = "每页条数最小为 1")
    @Max(value = 500, message = "每页条数最大为 500")
    private Integer pageSize = 10;
}
