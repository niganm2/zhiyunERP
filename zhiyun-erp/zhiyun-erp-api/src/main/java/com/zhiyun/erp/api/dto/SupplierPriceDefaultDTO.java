package com.zhiyun.erp.api.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 物料默认供应商价格：取运算日期内最新生效的供应商价格行。
 * MRP 生成采购建议时用它回填建议供应商、建议单价与税率，供按供应商分组转单。
 */
@Data
public class SupplierPriceDefaultDTO {

    /** 物料 ID */
    private Long materialId;

    /** 供应商 ID */
    private Long supplierId;

    /** 供应商编码 */
    private String supplierCode;

    /** 供应商名称 */
    private String supplierName;

    /** 未税单价 */
    private BigDecimal price;

    /** 税率，小数形式（0.13 表示 13%） */
    private BigDecimal taxRate;

    /** 生效日期，yyyy-MM-dd */
    private String effectiveDate;
}
