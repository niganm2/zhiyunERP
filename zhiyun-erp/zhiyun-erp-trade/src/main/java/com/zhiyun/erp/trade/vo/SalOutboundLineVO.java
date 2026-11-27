package com.zhiyun.erp.trade.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 销售出库单明细行出参：含物料与货位名称、出库成本价。
 */
@Data
public class SalOutboundLineVO {

    /** 明细主键 */
    private Long id;

    /** 所属出库单 ID */
    private Long outboundId;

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

    /** 出库数量 */
    private BigDecimal qty;

    /** 销售未税单价 */
    private BigDecimal price;

    /** 出库成本单价 */
    private BigDecimal costPrice;

    /** 行销售金额（未税） */
    private BigDecimal amount;

    /** 来源销售订单行 ID */
    private Long sourceLineId;

    /** 货位 ID，0 表示不指定货位 */
    private Long locationId;

    /** 货位编码（Feign 补齐） */
    private String locationCode;

    /** 货位名称（Feign 补齐） */
    private String locationName;

    /** 行号 */
    private Integer lineNo;
}
