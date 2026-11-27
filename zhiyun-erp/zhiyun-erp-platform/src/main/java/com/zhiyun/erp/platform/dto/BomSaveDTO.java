package com.zhiyun.erp.platform.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * BOM 新增 / 修改入参：头部字段 + 明细全量列表。
 * 修改时明细按「全量替换」处理，前端需把完整明细一起提交。
 */
@Data
public class BomSaveDTO {

    /** 主键；新增时为空，修改时必填 */
    private Long id;

    /** BOM 编码，业务唯一 */
    @NotBlank(message = "BOM 编码不能为空")
    @Size(max = 64, message = "BOM 编码不能超过 64 个字符")
    private String bomCode;

    /** 产出物料（父件）ID */
    @NotNull(message = "产出物料不能为空")
    private Long materialId;

    /** 版本号，不传时默认 V1 */
    @Size(max = 32, message = "版本号不能超过 32 个字符")
    private String bomVersion;

    /** 生效日期 */
    @NotNull(message = "生效日期不能为空")
    private LocalDate effectiveDate;

    /** 状态：1 启用 0 停用，不传默认 1 */
    private Integer status;

    /** 备注 */
    @Size(max = 255, message = "备注不能超过 255 个字符")
    private String remark;

    /** 明细行，至少一行；@Valid 保证每个子行都会执行自身校验 */
    @NotEmpty(message = "BOM 至少需要一行明细")
    @Valid
    private List<BomLineSaveDTO> lines;
}
