package com.zhiyun.erp.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 销售订单明细行（erp_trade.sal_order_line）。
 * 该表没有 deleted 列：明细采用「全量替换」维护（先删旧行再插新行），不做逻辑删除。
 */
@Data
@TableName("sal_order_line")
public class SalOrderLine {

    /** 主键，雪花 ID，对外序列化为字符串 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属销售订单 ID，指向 sal_order.id */
    private Long orderId;

    /** 物料 ID，指向 erp_md.md_material.id，跨库只存 ID 不建外键 */
    private Long materialId;

    /** 销售数量 */
    private BigDecimal qty;

    /** 销售未税单价 */
    private BigDecimal price;

    /** 税率，小数形式，如 0.13 表示 13% */
    private BigDecimal taxRate;

    /** 行金额（未税）：qty × price，保存时由后端计算写入，保留 2 位 */
    private BigDecimal amount;

    /** 已出库数量：出库单审核时累加，用于判断订单是否全部发货 */
    private BigDecimal shippedQty;

    /** 行号，从 1 开始，保证明细展示顺序稳定 */
    private Integer lineNo;
}
