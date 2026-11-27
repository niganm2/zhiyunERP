package com.zhiyun.erp.api.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 跨服务创建采购订单的明细行入参。
 * 行金额由交易服务后端按 qty × price 计算，此处不传。
 */
@Data
public class PurOrderCreateLineDTO {

    /** 物料 ID */
    private Long materialId;

    /** 采购数量，必须大于 0 */
    private BigDecimal qty;

    /** 未税单价，不能为负 */
    private BigDecimal price;

    /** 税率，小数形式（0.13 表示 13%），取值 0 ~ 1 */
    private BigDecimal taxRate;
}
