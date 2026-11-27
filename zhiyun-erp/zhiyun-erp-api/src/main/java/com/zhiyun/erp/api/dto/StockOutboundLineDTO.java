package com.zhiyun.erp.api.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 出库请求明细行：只传业务数量与库位，成本由库存服务按当前移动加权均价决定并回传。
 */
@Data
public class StockOutboundLineDTO {

    /** 单据行号，从 1 开始，与业务单据号一起构成台账幂等唯一键 */
    private Integer lineNo;

    /** 物料 ID */
    private Long materialId;

    /** 仓库 ID */
    private Long warehouseId;

    /** 货位 ID，0 表示不指定货位 */
    private Long locationId;

    /** 本次出库数量，必须大于 0 */
    private BigDecimal qty;

    /**
     * 来源单据行号：出库需要核销预占时，指向预占单据的行号（如销售订单行号）。
     * 为空表示本行无预占，出库时按「货位在库 − 仓库级锁定」校验可用量。
     */
    private Integer refLineNo;
}
