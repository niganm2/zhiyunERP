package com.zhiyun.erp.api.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 物料库存均价，供生产完工入库时按领料成本估算成品单位成本。
 */
@Data
public class MaterialCostDTO {

    /** 物料主键 */
    private Long materialId;

    /** 移动加权平均单价 */
    private BigDecimal avgCost;
}
