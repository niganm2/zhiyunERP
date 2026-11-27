package com.zhiyun.erp.trade.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 采购入库单列表 / 详情头部出参。
 * 供应商、仓库编码与名称属于主数据，本服务库里没有，由 Feign 调 erp-platform 批量补齐。
 */
@Data
public class PurInboundVO {

    /** 主键 */
    private Long id;

    /** 入库单号，如 PI202611070001 */
    private String inboundNo;

    /** 来源采购订单号 */
    private String sourceDocNo;

    /** 来源采购订单 ID：表里只存单号，详情接口按单号反查回填，编辑草稿时选单回显用 */
    private Long sourceOrderId;

    /** 供应商 ID */
    private Long supplierId;

    /** 供应商编码，如 SUP-001（Feign 补齐） */
    private String supplierCode;

    /** 供应商名称（Feign 补齐） */
    private String supplierName;

    /** 收货仓库 ID */
    private Long warehouseId;

    /** 仓库编码，如 WH01（Feign 补齐） */
    private String warehouseCode;

    /** 仓库名称（Feign 补齐） */
    private String warehouseName;

    /** 入库日期 */
    private LocalDate inboundDate;

    /** 合计数量 */
    private BigDecimal totalQty;

    /** 合计金额（未税） */
    private BigDecimal totalAmount;

    /** 状态：0 草稿 / 1 已入库 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 明细行数，列表页展示用，避免为每行都查一次明细 */
    private Integer lineCount;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 明细行：仅详情接口填充，列表接口为 null，避免列表响应体过大 */
    private List<PurInboundLineVO> lines;
}
