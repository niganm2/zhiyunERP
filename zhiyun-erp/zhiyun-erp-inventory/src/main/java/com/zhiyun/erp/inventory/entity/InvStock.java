package com.zhiyun.erp.inventory.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 库存余额（erp_inv.inv_stock）。
 * 唯一键 (material_id, warehouse_id, location_id) 保证同一物料同一货位只有一条余额记录；
 * 表结构与库存台账 inv_stock_txn 配合使用：余额用于查询，台账用于追溯。
 */
@Data
@TableName("inv_stock")
public class InvStock {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 物料 ID，指向 erp_md.md_material.id，跨库只存 ID 不建外键 */
    private Long materialId;

    /** 仓库 ID，指向 erp_md.md_warehouse.id */
    private Long warehouseId;

    /** 货位 ID，指向 erp_md.md_location.id，0 表示不区分货位 */
    private Long locationId;

    /** 现有库存数量，保留 4 位小数 */
    private BigDecimal qtyOnHand;

    /** 锁库数量（已被销售订单等占用），可用量 = 现有量 - 锁库量 */
    private BigDecimal qtyLocked;

    /** 移动加权平均成本单价，入库时按加权公式重算 */
    private BigDecimal avgCost;

    /** 乐观锁版本号：每次更新 +1，用于防止并发入库互相覆盖 */
    @Version
    private Integer version;

    /** 更新时间，由数据库 ON UPDATE CURRENT_TIMESTAMP 自动维护 */
    private LocalDateTime updateTime;
}
