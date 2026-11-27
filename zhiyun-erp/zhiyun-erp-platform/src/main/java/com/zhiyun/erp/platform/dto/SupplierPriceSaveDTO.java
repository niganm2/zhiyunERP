package com.zhiyun.erp.platform.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 供应商价格新增 / 修改入参。
 * 新增时不传 id；修改时 id 必传。同一供应商 + 物料 + 生效日期不允许重复。
 */
@Data
public class SupplierPriceSaveDTO {

    /** 主键：新增时不传，修改时必传 */
    private Long id;

    /** 供应商 ID，必须存在且启用 */
    @NotNull(message = "请选择供应商")
    private Long supplierId;

    /** 物料 ID，必须存在且启用 */
    @NotNull(message = "请选择物料")
    private Long materialId;

    /** 未税单价，不能为负数 */
    @NotNull(message = "请输入未税单价")
    @DecimalMin(value = "0", message = "未税单价不能为负数")
    @DecimalMax(value = "99999999.9999", message = "未税单价不能超过 99999999.9999")
    private BigDecimal price;

    /** 税率，小数形式，取值 0 ~ 1（如 0.13 表示 13%） */
    @NotNull(message = "请输入税率")
    @DecimalMin(value = "0", message = "税率不能小于 0")
    @DecimalMax(value = "1", message = "税率不能大于 1")
    private BigDecimal taxRate;

    /** 生效日期 */
    @NotNull(message = "请选择生效日期")
    private LocalDate effectiveDate;

    /** 失效日期，为空表示长期有效；不为空时必须不早于生效日期 */
    private LocalDate expireDate;

    /** 状态：1 启用 0 停用，不传时默认启用 */
    @Min(value = 0, message = "状态只能为 0 或 1")
    @Max(value = 1, message = "状态只能为 0 或 1")
    private Integer status;
}
