package com.zhiyun.erp.inventory.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 库存预占出参：回答「谁占用了库存」。
 * 物料、仓库名称属于主数据，由 Feign 调 erp-platform 批量补齐。
 */
@Data
public class ReservationVO {

    /** 预占记录主键 */
    private Long id;

    /** 业务类型：1 销售订单预占 */
    private Integer bizType;

    /** 业务类型名称（后端翻译） */
    private String bizTypeName;

    /** 业务单号（销售订单号） */
    private String bizDocNo;

    /** 单据行号 */
    private Integer lineNo;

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

    /** 剩余预占量：出库核销时递减，归 0 即已核销 */
    private BigDecimal qty;

    /** 状态：0 生效中 / 1 已核销 / 2 已释放 */
    private Integer status;

    /** 状态名称（后端翻译） */
    private String statusName;

    /** 过期时间（预留自动释放能力） */
    private LocalDateTime expireTime;

    /** 核销 / 释放时间 */
    private LocalDateTime confirmTime;

    /** 创建时间 */
    private LocalDateTime createTime;
}
