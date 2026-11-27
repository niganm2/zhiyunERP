package com.zhiyun.erp.platform.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 物料新增 / 修改入参。
 * 新增时不传 id 与 version；修改时两者都必传（version 用于乐观锁校验）。
 * avg_cost 不接收：该字段只由库存核算回写。
 */
@Data
public class MaterialSaveDTO {

    /** 主键：新增时不传，修改时必传 */
    private Long id;

    /** 物料编码，全局唯一 */
    @NotBlank(message = "物料编码不能为空")
    @Size(max = 64, message = "物料编码长度不能超过 64 个字符")
    private String materialCode;

    /** 物料名称 */
    @NotBlank(message = "物料名称不能为空")
    @Size(max = 128, message = "物料名称长度不能超过 128 个字符")
    private String materialName;

    /** 所属分类 ID，必须存在且启用 */
    @NotNull(message = "请选择物料分类")
    private Long categoryId;

    /** 计量单位 ID，必须存在且启用 */
    @NotNull(message = "请选择计量单位")
    private Long unitId;

    /** 物料类型：1 原材料 2 半成品 3 成品 4 外购件 */
    @NotNull(message = "请选择物料类型")
    @Min(value = 1, message = "物料类型必须为 1~4")
    @Max(value = 4, message = "物料类型必须为 1~4")
    private Integer materialType;

    /** 规格型号 */
    @Size(max = 128, message = "规格型号长度不能超过 128 个字符")
    private String spec;

    /** 安全库存，不能为负数 */
    @DecimalMin(value = "0", message = "安全库存不能为负数")
    @DecimalMax(value = "999999999.9999", message = "安全库存不能超过 999999999.9999")
    private BigDecimal safetyStock;

    /** 标准成本，不能为负数 */
    @DecimalMin(value = "0", message = "标准成本不能为负数")
    @DecimalMax(value = "99999999.99", message = "标准成本不能超过 99999999.99")
    private BigDecimal standardCost;

    /** 状态：1 启用 0 停用，不传时默认启用 */
    @Min(value = 0, message = "状态只能为 0 或 1")
    @Max(value = 1, message = "状态只能为 0 或 1")
    private Integer status;

    /** 乐观锁版本号，修改时必填；新增时忽略 */
    private Integer version;

    /** 备注 */
    @Size(max = 255, message = "备注长度不能超过 255 个字符")
    private String remark;
}
