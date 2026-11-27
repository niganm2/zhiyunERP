package com.zhiyun.erp.platform.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * BOM 明细行入参。
 * 明细只接收子件、用量、损耗率，不回传 bomId（由主表 id 决定）。
 */
@Data
public class BomLineSaveDTO {

    /** 子件物料 ID */
    @NotNull(message = "子件物料不能为空")
    private Long materialId;

    /** 单位用量：做 1 个父件需要多少子件，必须大于 0 */
    @NotNull(message = "单位用量不能为空")
    @DecimalMin(value = "0.0001", message = "单位用量必须大于 0")
    @DecimalMax(value = "999999999.9999", message = "单位用量不能超过 999999999.9999")
    private BigDecimal qtyPer;

    /** 损耗率，0~1 之间，不传按 0 处理 */
    @DecimalMin(value = "0.0", message = "损耗率不能为负数")
    @DecimalMax(value = "1.0", message = "损耗率不能大于 1")
    private BigDecimal lossRate;

    /** 行号，不传时按顺序自动编号 */
    private Integer lineNo;

    /** 行备注 */
    @Size(max = 255, message = "行备注不能超过 255 个字符")
    private String remark;
}
