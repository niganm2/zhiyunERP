package com.zhiyun.erp.inventory.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 库存余额出参。
 * 物料、仓库、货位名称属于主数据，由 Feign 调 erp-platform 批量补齐。
 */
@Data
public class StockVO {

    /** 库存记录主键 */
    private Long id;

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

    /** 仓库 ID */
    private Long warehouseId;

    /** 仓库编码（Feign 补齐） */
    private String warehouseCode;

    /** 仓库名称（Feign 补齐） */
    private String warehouseName;

    /** 货位 ID，0 表示未指定货位 */
    private Long locationId;

    /** 货位编码（Feign 补齐） */
    private String locationCode;

    /** 货位名称（Feign 补齐） */
    private String locationName;

    /** 在库数量 */
    private BigDecimal qtyOnHand;

    /** 锁定数量（预占未出库） */
    private BigDecimal qtyLocked;

    /** 可用数量 = 在库数量 - 锁定数量，前端直接展示，避免各页面重复计算 */
    private BigDecimal availableQty;

    /** 移动加权平均成本（未税） */
    private BigDecimal avgCost;

    /** 库存金额 = 在库数量 × 均价，保留 2 位 */
    private BigDecimal stockAmount;

    /** 乐观锁版本号，每次库存变动 +1 */
    private Integer version;

    /** 最后变动时间 */
    private LocalDateTime updateTime;
}
