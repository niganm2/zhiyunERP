package com.zhiyun.erp.api.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 预占请求明细行：只传物料与数量，预占统一落到 (物料, 仓库, 货位=0) 的仓库级锁定行上。
 */
@Data
public class StockReserveLineDTO {

    /** 单据行号，与业务单据号一起构成预占唯一键 */
    private Integer lineNo;

    /** 物料 ID */
    private Long materialId;

    /** 预占数量，必须大于 0 */
    private BigDecimal qty;
}
