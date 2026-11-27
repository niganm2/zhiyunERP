package com.zhiyun.erp.production.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * MRP 采购建议转单回写入参。
 * 采购订单由前端调用 trade 接口创建，创建成功后把单号回写到建议行，标记已转单。
 */
@Data
public class MrpConvertDTO {

    /** 转单生成的采购订单号，例如 PO202611090001 */
    @NotBlank(message = "采购订单号不能为空")
    @Size(max = 40, message = "采购订单号不能超过 40 个字符")
    private String docNo;
}
