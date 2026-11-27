package com.zhiyun.erp.inventory.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 库存余额分页查询入参。
 */
@Data
public class StockQuery {

    /** 物料 ID，精确匹配 */
    private Long materialId;

    /** 仓库 ID，精确匹配 */
    private Long warehouseId;

    /** 货位 ID，精确匹配；0 表示未指定货位的库存 */
    private Long locationId;

    /** true 时只查有库存（在库数量 > 0）的记录，默认查全部 */
    private Boolean onlyPositive;

    /** 页码，从 1 开始 */
    @Min(value = 1, message = "页码最小为 1")
    private Integer pageNo = 1;

    /** 每页条数，上限 500 */
    @Min(value = 1, message = "每页条数最小为 1")
    @Max(value = 500, message = "每页条数最大为 500")
    private Integer pageSize = 10;
}
