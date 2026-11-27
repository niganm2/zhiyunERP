package com.zhiyun.erp.inventory.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 库存台账流水出参：一次库存变动一行，可追溯业务单据与变动前后数量。
 */
@Data
public class StockTxnVO {

    /** 台账主键 */
    private Long id;

    /** 台账流水号，如 TX202611070001 */
    private String txnNo;

    /** 业务类型：1 采购入库 / 2 销售出库 / 3 生产领料 / 4 生产入库 / 5 盘点调整 */
    private Integer bizType;

    /** 业务类型名称，后端翻译后直接展示 */
    private String bizTypeName;

    /** 业务单据号，如采购入库单 PI202611070001 */
    private String bizDocNo;

    /** 单据行号 */
    private Integer lineNo;

    /** 出入方向：1 入库 / 2 出库 */
    private Integer direction;

    /** 出入方向名称 */
    private String directionName;

    /** 变动数量 */
    private BigDecimal qty;

    /** 变动前在库数量 */
    private BigDecimal qtyBefore;

    /** 变动后在库数量 */
    private BigDecimal qtyAfter;

    /** 本次单位成本（未税） */
    private BigDecimal unitCost;

    /** 变动金额 = 数量 × 单位成本 */
    private BigDecimal amount;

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

    /** 仓库名称（Feign 补齐） */
    private String warehouseName;

    /** 货位 ID，0 表示未指定货位 */
    private Long locationId;

    /** 货位编码（Feign 补齐） */
    private String locationCode;

    /** 货位名称（Feign 补齐） */
    private String locationName;

    /** 操作人标识，当前阶段统一记 system */
    private String operator;

    /** 备注 */
    private String remark;

    /** 记账时间 */
    private LocalDateTime createTime;
}
