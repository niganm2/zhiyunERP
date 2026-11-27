package com.zhiyun.erp.trade.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 销售出库单列表 / 详情头部出参。
 * 客户、仓库名称属于主数据，由 Feign 批量补齐。
 */
@Data
public class SalOutboundVO {

    /** 主键 */
    private Long id;

    /** 出库单号，如 SO-OUT202611070001 */
    private String outboundNo;

    /** 来源销售订单号 */
    private String sourceDocNo;

    /** 来源销售订单 ID：表里只存单号，详情接口按单号反查回填，编辑草稿时选单回显用 */
    private Long sourceOrderId;

    /** 客户 ID */
    private Long customerId;

    /** 客户编码（Feign 补齐） */
    private String customerCode;

    /** 客户名称（Feign 补齐） */
    private String customerName;

    /** 发货仓库 ID */
    private Long warehouseId;

    /** 仓库编码（Feign 补齐） */
    private String warehouseCode;

    /** 仓库名称（Feign 补齐） */
    private String warehouseName;

    /** 出库日期 */
    private LocalDate outboundDate;

    /** 合计数量 */
    private BigDecimal totalQty;

    /** 合计销售金额（未税） */
    private BigDecimal totalAmount;

    /** 合计出库成本 */
    private BigDecimal totalCost;

    /** 状态：0 草稿 / 1 已出库 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 明细行数，列表页展示用 */
    private Integer lineCount;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 明细行：仅详情接口填充，列表接口为 null */
    private List<SalOutboundLineVO> lines;
}
