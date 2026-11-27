package com.zhiyun.erp.platform.vo;

import lombok.Data;

/**
 * 计量单位展示对象：供物料表单下拉与单据选择使用。
 */
@Data
public class UnitVO {

    /** 单位主键，序列化为字符串 */
    private Long id;

    /** 单位编码，如 PCS / KG */
    private String unitCode;

    /** 单位名称，如 个 / 千克 */
    private String unitName;

    /** 数量精度（小数位数），如 2 表示保留两位 */
    private Integer qtyScale;

    /** 状态：1 启用 0 停用 */
    private Integer status;
}
