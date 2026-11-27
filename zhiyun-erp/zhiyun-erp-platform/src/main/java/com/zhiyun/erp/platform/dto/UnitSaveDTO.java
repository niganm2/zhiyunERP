package com.zhiyun.erp.platform.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 计量单位新增 / 修改入参。
 */
@Data
public class UnitSaveDTO {

    /** 主键；新增为空，修改必填 */
    private Long id;

    /** 单位编码，如 PCS，全局唯一 */
    @NotBlank(message = "单位编码不能为空")
    @Size(max = 32, message = "单位编码不能超过 32 个字符")
    private String unitCode;

    /** 单位名称，如 个 */
    @NotBlank(message = "单位名称不能为空")
    @Size(max = 64, message = "单位名称不能超过 64 个字符")
    private String unitName;

    /** 数量小数位：0 表示不允许小数，最多 6 位 */
    @NotNull(message = "数量小数位不能为空")
    @Min(value = 0, message = "数量小数位不能为负数")
    @Max(value = 6, message = "数量小数位最多 6 位")
    private Integer qtyScale;

    /** 状态：1 启用 0 停用，不传默认 1 */
    private Integer status;
}
