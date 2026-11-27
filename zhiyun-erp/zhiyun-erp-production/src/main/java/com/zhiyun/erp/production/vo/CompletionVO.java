package com.zhiyun.erp.production.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 完工入库单出参。
 */
@Data
public class CompletionVO {

    /** 主键 */
    private Long id;

    /** 完工单号 */
    private String completionNo;

    /** 来源工单 ID */
    private Long workOrderId;

    /** 来源工单号 */
    private String workOrderNo;

    /** 产出物料 ID：取自工单 */
    private Long materialId;

    /** 产出物料编码（Feign 补齐） */
    private String materialCode;

    /** 产出物料名称（Feign 补齐） */
    private String materialName;

    /** 规格（Feign 补齐） */
    private String spec;

    /** 单位（Feign 补齐） */
    private String unitName;

    /** 入库仓库 ID */
    private Long warehouseId;

    /** 仓库编码（Feign 补齐） */
    private String warehouseCode;

    /** 仓库名称（Feign 补齐） */
    private String warehouseName;

    /** 完工入库数量 */
    private BigDecimal qty;

    /** 单位成本：审核入库后按领料成本估算 */
    private BigDecimal unitCost;

    /** 入库成本合计 */
    private BigDecimal totalCost;

    /** 完工日期 */
    private LocalDate completeDate;

    /** 状态：0 草稿 / 1 已入库 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;
}
