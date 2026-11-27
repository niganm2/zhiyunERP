package com.zhiyun.erp.production.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 工单用料明细出参。
 */
@Data
public class WorkOrderLineVO {

    /** 主键：新增领料单时作为 sourceLineId 回传 */
    private Long id;

    /** 所属工单 ID */
    private Long workOrderId;

    /** 用料物料 ID */
    private Long materialId;

    /** 物料编码（Feign 补齐） */
    private String materialCode;

    /** 物料名称（Feign 补齐） */
    private String materialName;

    /** 物料规格（Feign 补齐） */
    private String spec;

    /** 物料单位（Feign 补齐） */
    private String unitName;

    /** 需求数量 */
    private BigDecimal requireQty;

    /** 已领用数量 */
    private BigDecimal issuedQty;

    /** 剩余可领用数量 = 需求数量 − 已领用数量 */
    private BigDecimal remainQty;

    /** 行号 */
    private Integer lineNo;
}
