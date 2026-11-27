package com.zhiyun.erp.platform.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 供应商价格历史，对应表 md_supplier_price。
 * 同一供应商 + 物料可有多条按生效日期区分的价格，MRP 取运算日期内最新生效的一条作为默认供应商。
 */
@Data
@TableName("md_supplier_price")
public class SupplierPrice {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 供应商 ID */
    private Long supplierId;

    /** 物料 ID */
    private Long materialId;

    /** 未税单价 */
    private BigDecimal price;

    /** 税率，小数形式（0.13 表示 13%） */
    private BigDecimal taxRate;

    /** 生效日期 */
    private LocalDate effectiveDate;

    /** 失效日期，为空表示长期有效 */
    private LocalDate expireDate;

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
