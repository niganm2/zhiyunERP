package com.zhiyun.erp.trade.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 采购入库单明细行入参。
 * 行金额 amount 不接收前端值，由后端按 qty × price 计算（保留 2 位小数）。
 */
@Data
public class PurInboundLineSaveDTO {

    /** 来源采购订单行 ID，用于审核时回写已入库数量 */
    @NotNull(message = "来源采购订单行不能为空")
    private Long sourceLineId;

    /** 物料 ID，必须与来源采购订单行一致 */
    @NotNull(message = "物料不能为空")
    private Long materialId;

    /** 本次入库数量，必须大于 0 */
    @NotNull(message = "入库数量不能为空")
    @DecimalMin(value = "0.0001", message = "入库数量必须大于 0")
    @DecimalMax(value = "999999999.9999", message = "入库数量不能超过 999999999.9999")
    private BigDecimal qty;

    /** 入库未税单价，不能为负 */
    @NotNull(message = "入库单价不能为空")
    @DecimalMin(value = "0.0000", message = "入库单价不能为负数")
    @DecimalMax(value = "99999999.9999", message = "入库单价不能超过 99999999.9999")
    private BigDecimal price;

    /** 货位 ID，可为空，为空时按 0（不指定货位）入库 */
    private Long locationId;
}
