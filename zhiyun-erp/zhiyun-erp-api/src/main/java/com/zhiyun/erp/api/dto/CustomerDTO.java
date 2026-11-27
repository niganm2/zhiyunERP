package com.zhiyun.erp.api.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 客户跨服务契约：trade 下单 / 出库选择客户、审核销售订单做信用校验时使用。
 * 字段与 platform 返回保持一致，序列化字段名即 JSON 字段名。
 */
@Data
public class CustomerDTO {

    /** 客户主键 */
    private Long id;

    /** 客户编码，唯一 */
    private String customerCode;

    /** 客户名称 */
    private String customerName;

    /** 联系人 */
    private String contact;

    /** 联系电话 */
    private String phone;

    /** 信用额度（元）：销售订单审核时校验订单金额不能超过该额度，0 表示不限额 */
    private BigDecimal creditLimit;

    /** 账期（天） */
    private Integer paymentTerm;

    /** 状态：1 启用 0 停用；options 接口只返回启用客户 */
    private Integer status;
}
