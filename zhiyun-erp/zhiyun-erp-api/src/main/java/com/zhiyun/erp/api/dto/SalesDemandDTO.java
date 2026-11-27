package com.zhiyun.erp.api.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 销售订单未发货需求行，供 MRP 作为独立需求来源。
 */
@Data
public class SalesDemandDTO {

    /** 销售订单号 */
    private String orderNo;

    /** 需求物料 ID */
    private Long materialId;

    /** 未发货数量 = 销售数量 − 已出库数量 */
    private BigDecimal remainQty;

    /** 要求交货日期，可为空 */
    private LocalDate deliveryDate;
}
