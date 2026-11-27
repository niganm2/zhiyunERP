package com.zhiyun.erp.api.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 物料库存可用量（跨仓库汇总），供 MRP 运算做净需求扣减。
 */
@Data
public class MaterialAvailabilityDTO {

    /** 物料 ID */
    private Long materialId;

    /** 现有库存数量合计 */
    private BigDecimal qtyOnHand;

    /** 锁库数量合计 */
    private BigDecimal qtyLocked;

    /** 可用量 = 现有量 − 锁库量 */
    private BigDecimal availableQty;
}
