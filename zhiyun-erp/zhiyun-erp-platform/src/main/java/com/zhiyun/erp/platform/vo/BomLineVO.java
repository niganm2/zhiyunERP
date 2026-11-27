package com.zhiyun.erp.platform.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * BOM 明细行展示对象：在子件 ID 之外补上编码、名称、规格、单位，便于前端直接渲染。
 */
@Data
public class BomLineVO {

    /** 明细行主键 */
    private Long id;

    /** 子件物料 ID */
    private Long materialId;

    /** 子件物料编码 */
    private String materialCode;

    /** 子件物料名称 */
    private String materialName;

    /** 子件规格型号 */
    private String spec;

    /** 子件计量单位名称 */
    private String unitName;

    /** 单位用量 */
    private BigDecimal qtyPer;

    /** 损耗率 0~1 */
    private BigDecimal lossRate;

    /** 行号 */
    private Integer lineNo;

    /** 行备注 */
    private String remark;
}
