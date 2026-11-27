package com.zhiyun.erp.production.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * MRP 生产建议转生产工单入参。
 * 用料明细由后端按该物料启用 BOM 自动展开，前端只需指定产出物料与数量。
 */
@Data
public class MrpToWorkOrderDTO {

    /** MRP 建议行 ID：传入后转单成功会回写已转单标记，防止重复生成 */
    private Long suggestionId;

    /** 产出物料 ID（必须是已配置启用 BOM 的物料） */
    @NotNull(message = "产出物料不能为空")
    private Long materialId;

    /** 计划生产数量，必须大于 0 */
    @NotNull(message = "计划生产数量不能为空")
    @DecimalMin(value = "0.0001", message = "计划生产数量必须大于 0")
    @DecimalMax(value = "999999999.9999", message = "计划生产数量不能超过 999999999.9999")
    private BigDecimal qty;

    /** 计划开工日期；为空默认取当天 */
    private LocalDate planStart;

    /** 计划完工日期；为空默认计划开工日期 + 7 天 */
    private LocalDate planEnd;

    /** 备注；为空时写入「MRP 运算生成」 */
    private String remark;
}
