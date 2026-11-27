package com.zhiyun.erp.api.dto;

import lombok.Data;

/**
 * 供应商精简信息，采购订单下单时展示与选择用。
 */
@Data
public class SupplierDTO {

    /** 供应商主键（雪花 ID，序列化为字符串） */
    private Long id;

    /** 供应商编码 */
    private String supplierCode;

    /** 供应商名称 */
    private String supplierName;

    /** 联系人 */
    private String contact;

    /** 联系电话 */
    private String phone;

    /** 账期（天） */
    private Integer paymentTerm;

    /** 状态：1 启用 0 停用 */
    private Integer status;
}
