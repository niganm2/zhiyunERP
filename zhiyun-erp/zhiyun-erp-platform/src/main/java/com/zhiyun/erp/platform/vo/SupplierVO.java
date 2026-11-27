package com.zhiyun.erp.platform.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 供应商列表 / 详情返回体。
 */
@Data
public class SupplierVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键，输出为字符串（全局 Jackson 处理） */
    private Long id;

    /** 供应商编码 */
    private String supplierCode;

    /** 供应商名称 */
    private String supplierName;

    /** 联系人 */
    private String contact;

    /** 联系电话 */
    private String phone;

    /** 地址 */
    private String address;

    /** 税号 */
    private String taxNo;

    /** 账期（天） */
    private Integer paymentTerm;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
