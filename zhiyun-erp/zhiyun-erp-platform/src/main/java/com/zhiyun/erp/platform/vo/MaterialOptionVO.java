package com.zhiyun.erp.platform.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 物料下拉选项，供 BOM 选料、订单选料弹窗使用。
 */
@Data
public class MaterialOptionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 物料 ID */
    private Long id;

    /** 物料编码 */
    private String materialCode;

    /** 物料名称 */
    private String materialName;

    /** 规格型号 */
    private String spec;

    /** 单位名称 */
    private String unitName;
}
