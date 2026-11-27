package com.zhiyun.erp.api.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 入库明细行：由 trade 审核入库单时按单据行组装，库存服务据此增加库存并写台账。
 */
@Data
public class StockInboundLineDTO {

    /** 行号：与业务单据行号一致，配合单据号构成幂等唯一键 */
    private Integer lineNo;

    /** 物料 ID */
    private Long materialId;

    /** 仓库 ID */
    private Long warehouseId;

    /** 货位 ID，传 0 表示不区分货位 */
    private Long locationId;

    /** 入库数量，必须大于 0 */
    private BigDecimal qty;

    /** 入库单价（未税），用于移动加权平均成本计算 */
    private BigDecimal unitCost;
}
