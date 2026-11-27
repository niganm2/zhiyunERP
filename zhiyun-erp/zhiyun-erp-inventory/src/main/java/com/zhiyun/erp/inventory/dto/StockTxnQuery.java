package com.zhiyun.erp.inventory.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDate;

/**
 * 库存台账分页查询入参。
 */
@Data
public class StockTxnQuery {

    /** 物料 ID，精确匹配 */
    private Long materialId;

    /** 仓库 ID，精确匹配 */
    private Long warehouseId;

    /** 货位 ID，精确匹配 */
    private Long locationId;

    /** 业务类型：1 采购入库 / 2 销售出库 / 3 生产领料 / 4 生产入库 / 5 盘点调整 */
    private Integer bizType;

    /** 出入方向：1 入库 / 2 出库 */
    private Integer direction;

    /** 业务单号，模糊匹配 */
    private String bizDocNo;

    /** 记账日期起（含） */
    private LocalDate dateFrom;

    /** 记账日期止（含） */
    private LocalDate dateTo;

    /** 页码，从 1 开始 */
    @Min(value = 1, message = "页码最小为 1")
    private Integer pageNo = 1;

    /** 每页条数，上限 500 */
    @Min(value = 1, message = "每页条数最小为 1")
    @Max(value = 500, message = "每页条数最大为 500")
    private Integer pageSize = 10;
}
