package com.zhiyun.erp.api.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 出库过账结果行：按单据行号回传出库成本（过账时刻的移动加权均价），
 * 调用方（trade）用它回写出库单明细的 cost_price 并汇总 total_cost。
 */
@Data
public class StockOutboundCostDTO {

    /** 单据行号，与请求中的 lineNo 一一对应 */
    private Integer lineNo;

    /** 出库成本单价（过账时刻的移动加权均价，4 位小数） */
    private BigDecimal unitCost;

    /** 出库成本金额 = 数量 × 成本单价（2 位小数） */
    private BigDecimal amount;
}
