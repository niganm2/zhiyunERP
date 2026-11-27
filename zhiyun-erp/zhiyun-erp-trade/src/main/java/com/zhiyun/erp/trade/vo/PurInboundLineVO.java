package com.zhiyun.erp.trade.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 采购入库单明细行出参。
 * 物料、货位编码与名称属于主数据，由 Feign 调 erp-platform 批量补齐。
 */
@Data
public class PurInboundLineVO {

    /** 明细主键 */
    private Long id;

    /** 所属入库单 ID */
    private Long inboundId;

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

    /** 本次入库数量 */
    private BigDecimal qty;

    /** 入库未税单价 */
    private BigDecimal price;

    /** 行金额（未税），qty × price */
    private BigDecimal amount;

    /** 来源采购订单行 ID */
    private Long sourceLineId;

    /** 货位 ID，0 表示不指定货位 */
    private Long locationId;

    /** 货位编码（Feign 补齐） */
    private String locationCode;

    /** 货位名称（Feign 补齐） */
    private String locationName;

    /** 行号，从 1 开始 */
    private Integer lineNo;
}
