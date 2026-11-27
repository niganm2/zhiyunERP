package com.zhiyun.erp.production.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 完工入库单新增 / 修改入参。
 * 单位成本与成本合计不接收前端值，审核入库时由后端按领料成本估算。
 */
@Data
public class CompletionSaveDTO {

    /** 主键；新增时为空，修改时必填 */
    private Long id;

    /** 来源生产工单 ID：必须是已下达或生产中的工单 */
    @NotNull(message = "来源工单不能为空")
    private Long workOrderId;

    /** 入库仓库 ID（成品仓） */
    @NotNull(message = "入库仓库不能为空")
    private Long warehouseId;

    /** 本次完工入库数量，必须大于 0，且累计不得超过工单计划数量 */
    @NotNull(message = "完工数量不能为空")
    @DecimalMin(value = "0.0001", message = "完工数量必须大于 0")
    @DecimalMax(value = "999999999.9999", message = "完工数量不能超过 999999999.9999")
    private BigDecimal qty;

    /** 完工日期 */
    @NotNull(message = "完工日期不能为空")
    private LocalDate completeDate;

    /** 备注 */
    @Size(max = 255, message = "备注不能超过 255 个字符")
    private String remark;
}
