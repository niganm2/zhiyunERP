package com.zhiyun.erp.platform.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 供应商新增 / 修改入参。
 * 新增时不传 id；修改时 id 必传。供应商编码全局唯一。
 */
@Data
public class SupplierSaveDTO {

    /** 主键：新增时不传，修改时必传 */
    private Long id;

    /** 供应商编码，全局唯一 */
    @NotBlank(message = "供应商编码不能为空")
    @Size(max = 64, message = "供应商编码长度不能超过 64 个字符")
    private String supplierCode;

    /** 供应商名称 */
    @NotBlank(message = "供应商名称不能为空")
    @Size(max = 128, message = "供应商名称长度不能超过 128 个字符")
    private String supplierName;

    /** 联系人 */
    @Size(max = 64, message = "联系人长度不能超过 64 个字符")
    private String contact;

    /** 联系电话 */
    @Size(max = 32, message = "联系电话长度不能超过 32 个字符")
    private String phone;

    /** 地址 */
    @Size(max = 255, message = "地址长度不能超过 255 个字符")
    private String address;

    /** 税号 */
    @Size(max = 64, message = "税号长度不能超过 64 个字符")
    private String taxNo;

    /** 账期（天），采购下单默认按此计算到期日 */
    @NotNull(message = "请输入账期")
    @Min(value = 0, message = "账期不能为负数")
    @Max(value = 3650, message = "账期不能超过 3650 天")
    private Integer paymentTerm;

    /** 状态：1 启用 0 停用，不传时默认启用 */
    @Min(value = 0, message = "状态只能为 0 或 1")
    @Max(value = 1, message = "状态只能为 0 或 1")
    private Integer status;
}
