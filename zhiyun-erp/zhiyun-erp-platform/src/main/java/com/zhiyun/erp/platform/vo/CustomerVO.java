package com.zhiyun.erp.platform.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 客户列表 / 详情返回体。
 */
@Data
public class CustomerVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键，输出为字符串（全局 Jackson 处理） */
    private Long id;

    /** 客户编码 */
    private String customerCode;

    /** 客户名称 */
    private String customerName;

    /** 联系人 */
    private String contact;

    /** 联系电话 */
    private String phone;

    /** 地址 */
    private String address;

    /** 税号 */
    private String taxNo;

    /** 信用额度（元），0 表示不限额 */
    private BigDecimal creditLimit;

    /** 账期（天） */
    private Integer paymentTerm;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
