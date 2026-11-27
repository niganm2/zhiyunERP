package com.zhiyun.erp.trade.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 销售订单列表 / 详情头部出参。
 * customerCode、customerName 属于主数据（erp_md.md_customer），
 * 待 platform 补客户接口后由 Feign 批量补齐，当前字段可能为空。
 */
@Data
public class SalOrderVO {

    /** 主键 */
    private Long id;

    /** 销售单号，如 SO202611070001 */
    private String orderNo;

    /** 客户 ID */
    private Long customerId;

    /** 客户编码（Feign 补齐） */
    private String customerCode;

    /** 客户名称（Feign 补齐） */
    private String customerName;

    /** 下单日期 */
    private LocalDate orderDate;

    /** 要求交货日期 */
    private LocalDate deliveryDate;

    /** 发货仓库：审核时选定并做库存预占；0 表示未审核 */
    private Long warehouseId;

    /** 发货仓库名称，Feign 补齐 */
    private String warehouseName;

    /** 合计数量 */
    private BigDecimal totalQty;

    /** 合计金额（未税） */
    private BigDecimal totalAmount;

    /** 信用校验标记：0 未校验 / 1 已校验通过 */
    private Integer creditCheckFlag;

    /** 状态：0 草稿 / 1 已审核 / 2 部分出库 / 3 已完成 / 4 已关闭 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 明细行数，列表页展示用 */
    private Integer lineCount;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 明细行：仅详情接口填充，列表接口为 null */
    private List<SalOrderLineVO> lines;
}
