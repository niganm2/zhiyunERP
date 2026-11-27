package com.zhiyun.erp.platform.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 客户主数据，对应表 erp_md.md_customer。
 * 客户由平台服务维护，销售服务通过 Feign 只读获取。
 */
@Data
@TableName("md_customer")
public class Customer {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 客户编码，唯一 */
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

    /** 信用额度（元）：销售订单审核时校验，0 表示不限额 */
    private BigDecimal creditLimit;

    /** 账期（天） */
    private Integer paymentTerm;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    /** 逻辑删除标记：0 未删除 1 已删除 */
    @TableLogic
    private Integer deleted;

    /** 创建人 ID */
    private Long createBy;

    /** 创建时间，由数据库默认值填充 */
    private LocalDateTime createTime;

    /** 更新人 ID */
    private Long updateBy;

    /** 更新时间，由数据库 ON UPDATE 自动维护 */
    private LocalDateTime updateTime;
}
