package com.zhiyun.erp.platform.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 供应商主数据，对应表 md_supplier。
 * 供应商由平台服务（erp_md 库）维护，采购服务通过 Feign 只读获取。
 */
@Data
@TableName("md_supplier")
public class Supplier {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 供应商编码，唯一 */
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

    /** 账期（天），采购下单默认按此计算到期日 */
    private Integer paymentTerm;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    /** 逻辑删除标记：0 未删除 1 已删除，由 MyBatis-Plus 自动过滤 */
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
