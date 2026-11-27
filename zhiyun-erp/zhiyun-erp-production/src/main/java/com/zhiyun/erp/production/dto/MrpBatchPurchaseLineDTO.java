package com.zhiyun.erp.production.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * MRP 采购建议批量转采购订单的明细行入参。
 * 物料与建议行必须一致，数量、单价、税率由前端在弹窗内确认后提交。
 */
@Data
public class MrpBatchPurchaseLineDTO {

    /** 对应的 MRP 采购建议行 ID */
    @NotNull(message = "MRP 建议行不能为空")
    private Long suggestionId;

    /** 采购物料 ID，必须与建议行物料一致 */
    @NotNull(message = "采购物料不能为空")
    private Long materialId;

    /** 采购数量，必须大于 0 */
    @NotNull(message = "采购数量不能为空")
    @DecimalMin(value = "0.0001", message = "采购数量必须大于 0")
    @DecimalMax(value = "999999999.9999", message = "采购数量不能超过 999999999.9999")
    private BigDecimal qty;

    /** 未税单价，不能为负 */
    @NotNull(message = "单价不能为空")
    @DecimalMin(value = "0.0000", message = "单价不能为负数")
    @DecimalMax(value = "99999999.9999", message = "单价不能超过 99999999.9999")
    private BigDecimal price;

    /** 税率，小数形式（0.13 表示 13%），取值 0 ~ 1 */
    @NotNull(message = "税率不能为空")
    @DecimalMin(value = "0.0000", message = "税率不能为负数")
    @DecimalMax(value = "1.0000", message = "税率不能超过 1（即 100%）")
    private BigDecimal taxRate;
}
