package com.zhiyun.erp.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 销售出库单明细行（erp_trade.sal_outbound_line）。
 * 该表没有 deleted 列：明细采用「全量替换」维护，不做逻辑删除。
 * 唯一键 (outbound_id, line_no) 保证同一出库单内行号不重复。
 */
@Data
@TableName("sal_outbound_line")
public class SalOutboundLine {

    /** 主键，雪花 ID，对外序列化为字符串 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属出库单 ID，指向 sal_outbound.id */
    private Long outboundId;

    /** 物料 ID，指向 erp_md.md_material.id */
    private Long materialId;

    /** 本次出库数量 */
    private BigDecimal qty;

    /** 销售未税单价，默认取销售订单行单价，允许按实际调整 */
    private BigDecimal price;

    /** 出库成本单价：审核出库时按该仓库 / 货位的移动加权均价回写，草稿阶段为 0 */
    private BigDecimal costPrice;

    /** 行销售金额（未税）：qty × price，保存时由后端计算，保留 2 位 */
    private BigDecimal amount;

    /** 来源销售订单行 ID，指向 sal_order_line.id，审核出库时据此回写已出库数量；0 表示无来源 */
    private Long sourceLineId;

    /** 货位 ID，指向 erp_md.md_location.id，0 表示不指定货位 */
    private Long locationId;

    /** 行号，从 1 开始，保证明细展示顺序稳定 */
    private Integer lineNo;
}
