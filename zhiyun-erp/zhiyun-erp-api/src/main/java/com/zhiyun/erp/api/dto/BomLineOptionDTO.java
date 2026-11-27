package com.zhiyun.erp.api.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * BOM 明细选项：MRP 展开时按「父件用量 × (1 + 损耗率)」计算子件毛需求。
 */
@Data
public class BomLineOptionDTO {

    /** 子件物料 ID */
    private Long materialId;

    /** 单位用量：做 1 个父件需要多少子件 */
    private BigDecimal qtyPer;

    /** 损耗率，0~1 的小数，null 视为 0 */
    private BigDecimal lossRate;

    /** 行号，保持 BOM 明细原顺序 */
    private Integer lineNo;
}
