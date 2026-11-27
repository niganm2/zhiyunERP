package com.zhiyun.erp.trade.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 销售订单明细行入参。
 * 行金额 amount 不接收前端值，由后端按 qty × price 计算（保留 2 位小数）。
 */
@Data
public class SalOrderLineSaveDTO {

    /** 物料 ID，必须是启用状态的物料 */
    @NotNull(message = "物料不能为空")
    private Long materialId;

    /** 销售数量，必须大于 0 */
    @NotNull(message = "销售数量不能为空")
    @DecimalMin(value = "0.0001", message = "销售数量必须大于 0")
    @DecimalMax(value = "999999999.9999", message = "销售数量不能超过 999999999.9999")
    private BigDecimal qty;

    /** 销售未税单价，不能为负 */
    @NotNull(message = "单价不能为空")
    @DecimalMin(value = "0.0000", message = "单价不能为负数")
    @DecimalMax(value = "99999999.9999", message = "单价不能超过 99999999.9999")
    private BigDecimal price;

    /** 税率，小数形式，如 0.13 表示 13%，取值范围 0 ~ 1 */
    @NotNull(message = "税率不能为空")
    @DecimalMin(value = "0.0000", message = "税率不能为负数")
    @DecimalMax(value = "1.0000", message = "税率不能超过 1（即 100%）")
    private BigDecimal taxRate;
}
