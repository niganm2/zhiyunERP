package com.zhiyun.erp.platform.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 供应商价格列表 / 详情返回体。
 * 在表字段基础上补充供应商编码名称、物料编码名称规格、单位名称，避免前端二次查询。
 */
@Data
public class SupplierPriceVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键，输出为字符串（全局 Jackson 处理） */
    private Long id;

    /** 供应商 ID */
    private Long supplierId;

    /** 供应商编码，由 md_supplier 拼装 */
    private String supplierCode;

    /** 供应商名称，由 md_supplier 拼装 */
    private String supplierName;

    /** 物料 ID */
    private Long materialId;

    /** 物料编码，由 md_material 拼装 */
    private String materialCode;

    /** 物料名称，由 md_material 拼装 */
    private String materialName;

    /** 规格型号，由 md_material 拼装 */
    private String spec;

    /** 单位名称，由 md_unit 拼装 */
    private String unitName;

    /** 未税单价 */
    private BigDecimal price;

    /** 税率，小数形式（0.13 表示 13%） */
    private BigDecimal taxRate;

    /** 生效日期 */
    private LocalDate effectiveDate;

    /** 失效日期，为空表示长期有效 */
    private LocalDate expireDate;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
