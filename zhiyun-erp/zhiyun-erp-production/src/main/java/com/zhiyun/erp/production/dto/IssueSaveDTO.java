package com.zhiyun.erp.production.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 生产领料单新增 / 修改入参。
 */
@Data
public class IssueSaveDTO {

    /** 主键；新增时为空，修改时必填 */
    private Long id;

    /** 来源生产工单 ID：必须是已下达或生产中的工单 */
    @NotNull(message = "来源工单不能为空")
    private Long workOrderId;

    /** 领料仓库 ID */
    @NotNull(message = "领料仓库不能为空")
    private Long warehouseId;

    /** 领料日期 */
    @NotNull(message = "领料日期不能为空")
    private LocalDate issueDate;

    /** 备注 */
    @Size(max = 255, message = "备注不能超过 255 个字符")
    private String remark;

    /** 领料明细，至少一行 */
    @NotEmpty(message = "领料单至少需要一行明细")
    @Valid
    private List<IssueLineSaveDTO> lines;
}
