package com.zhiyun.erp.trade.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 采购订单列表 / 详情头部出参。
 * supplierCode、supplierName 属于主数据，本服务库里没有，由 Feign 调 erp-platform 批量补齐。
 */
@Data
public class PurOrderVO {

    /** 主键 */
    private Long id;

    /** 采购单号，如 PO202611060001 */
    private String orderNo;

    /** 供应商 ID */
    private Long supplierId;

    /** 供应商编码，如 SUP-001（Feign 补齐） */
    private String supplierCode;

    /** 供应商名称（Feign 补齐） */
    private String supplierName;

    /** 下单日期 */
    private LocalDate orderDate;

    /** 期望到货日期 */
    private LocalDate expectDate;

    /** 合计数量 */
    private BigDecimal totalQty;

    /** 合计金额（未税） */
    private BigDecimal totalAmount;

    /** 状态：0 草稿 / 1 已审核 / 2 部分入库 / 3 已完成 / 4 已关闭 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 明细行数，列表页展示用，避免为每行都查一次明细 */
    private Integer lineCount;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 明细行：仅详情接口填充，列表接口为 null，避免列表响应体过大 */
    private List<PurOrderLineVO> lines;
}
