package com.zhiyun.erp.production.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 领料明细出参。
 */
@Data
public class IssueLineVO {

    /** 主键 */
    private Long id;

    /** 所属领料单 ID */
    private Long issueId;

    /** 领用物料 ID */
    private Long materialId;

    /** 物料编码（Feign 补齐） */
    private String materialCode;

    /** 物料名称（Feign 补齐） */
    private String materialName;

    /** 物料规格（Feign 补齐） */
    private String spec;

    /** 物料单位（Feign 补齐） */
    private String unitName;

    /** 本次领用数量 */
    private BigDecimal qty;

    /** 来源工单用料行 ID */
    private Long sourceLineId;

    /** 来源工单用料行号：便于和工单明细对照 */
    private Integer sourceLineNo;

    /** 领料货位 ID */
    private Long locationId;

    /** 货位编码（Feign 补齐） */
    private String locationCode;

    /** 货位名称（Feign 补齐） */
    private String locationName;

    /** 行号 */
    private Integer lineNo;
}
