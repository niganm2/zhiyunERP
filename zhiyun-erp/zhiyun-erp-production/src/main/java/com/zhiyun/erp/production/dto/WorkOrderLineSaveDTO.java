package com.zhiyun.erp.production.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 工单用料明细入参：描述「生产该工单需要领用什么物料、多少数量」。
 */
@Data
public class WorkOrderLineSaveDTO {

    /** 用料物料 ID，必须是启用状态的物料 */
    @NotNull(message = "用料物料不能为空")
    private Long materialId;

    /** 需求数量，必须大于 0 */
    @NotNull(message = "需求数量不能为空")
    @DecimalMin(value = "0.0001", message = "需求数量必须大于 0")
    @DecimalMax(value = "999999999.9999", message = "需求数量不能超过 999999999.9999")
    private BigDecimal requireQty;
}
