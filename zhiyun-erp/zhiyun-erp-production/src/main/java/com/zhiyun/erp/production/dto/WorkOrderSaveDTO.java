package com.zhiyun.erp.production.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 生产工单新增 / 修改入参：头部字段 + 用料明细全量列表。
 */
@Data
public class WorkOrderSaveDTO {

    /** 主键；新增时为空，修改时必填 */
    private Long id;

    /** 产出物料 ID（成品 / 半成品） */
    @NotNull(message = "产出物料不能为空")
    private Long materialId;

    /** 计划生产数量，必须大于 0 */
    @NotNull(message = "计划生产数量不能为空")
    @DecimalMin(value = "0.0001", message = "计划生产数量必须大于 0")
    @DecimalMax(value = "999999999.9999", message = "计划生产数量不能超过 999999999.9999")
    private BigDecimal planQty;

    /** 计划开工日期 */
    @NotNull(message = "计划开工日期不能为空")
    private LocalDate planStart;

    /** 计划完工日期 */
    @NotNull(message = "计划完工日期不能为空")
    private LocalDate planEnd;

    /** 备注 */
    @Size(max = 255, message = "备注不能超过 255 个字符")
    private String remark;

    /** 用料明细，至少一行；@Valid 保证每个子行都执行自身校验 */
    @NotEmpty(message = "工单至少需要一行用料明细")
    @Valid
    private List<WorkOrderLineSaveDTO> lines;
}
