package com.zhiyun.erp.trade.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 销售出库单明细行入参。
 * 行金额与出库成本价由后端计算，不接收前端值。
 */
@Data
public class SalOutboundLineSaveDTO {

    /** 来源销售订单行 ID，必须属于本单来源订单 */
    @NotNull(message = "来源订单行不能为空")
    private Long sourceLineId;

    /** 物料 ID，必须与来源订单行物料一致 */
    @NotNull(message = "物料不能为空")
    private Long materialId;

    /** 本次出库数量，必须大于 0 且不超过订单剩余可出库数量 */
    @NotNull(message = "出库数量不能为空")
    @DecimalMin(value = "0.0001", message = "出库数量必须大于 0")
    @DecimalMax(value = "999999999.9999", message = "出库数量不能超过 999999999.9999")
    private BigDecimal qty;

    /** 销售未税单价，默认取订单行单价，不能为负 */
    @NotNull(message = "单价不能为空")
    @DecimalMin(value = "0.0000", message = "单价不能为负数")
    @DecimalMax(value = "99999999.9999", message = "单价不能超过 99999999.9999")
    private BigDecimal price;

    /** 货位 ID，0 或不传表示不指定货位 */
    private Long locationId;
}
