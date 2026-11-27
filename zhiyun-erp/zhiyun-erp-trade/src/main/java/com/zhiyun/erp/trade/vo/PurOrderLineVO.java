package com.zhiyun.erp.trade.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 采购订单明细行出参。
 * materialCode、materialName、spec、unitName 属于主数据，由 Feign 调 erp-platform 批量补齐。
 */
@Data
public class PurOrderLineVO {

    /** 明细主键 */
    private Long id;

    /** 所属采购订单 ID */
    private Long orderId;

    /** 物料 ID */
    private Long materialId;

    /** 物料编码，如 M-001（Feign 补齐） */
    private String materialCode;

    /** 物料名称（Feign 补齐） */
    private String materialName;

    /** 规格型号（Feign 补齐） */
    private String spec;

    /** 计量单位名称（Feign 补齐） */
    private String unitName;

    /** 采购数量 */
    private BigDecimal qty;

    /** 未税单价 */
    private BigDecimal price;

    /** 税率，小数形式，如 0.1300 */
    private BigDecimal taxRate;

    /** 行金额（未税），qty × price */
    private BigDecimal amount;

    /** 已入库数量 */
    private BigDecimal receivedQty;

    /** 行号，从 1 开始 */
    private Integer lineNo;
}
