package com.zhiyun.erp.trade.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 销售订单明细行出参。
 * 物料编码 / 名称 / 规格 / 单位属于主数据，由 Feign 调 erp-platform 批量补齐。
 */
@Data
public class SalOrderLineVO {

    /** 明细主键 */
    private Long id;

    /** 所属销售订单 ID */
    private Long orderId;

    /** 物料 ID */
    private Long materialId;

    /** 物料编码（Feign 补齐） */
    private String materialCode;

    /** 物料名称（Feign 补齐） */
    private String materialName;

    /** 规格型号（Feign 补齐） */
    private String spec;

    /** 计量单位名称（Feign 补齐） */
    private String unitName;

    /** 销售数量 */
    private BigDecimal qty;

    /** 销售未税单价 */
    private BigDecimal price;

    /** 税率 */
    private BigDecimal taxRate;

    /** 行金额（未税） */
    private BigDecimal amount;

    /** 已出库数量 */
    private BigDecimal shippedQty;

    /** 行号 */
    private Integer lineNo;
}
