package com.zhiyun.erp.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 采购入库单明细行（erp_trade.pur_inbound_line）。
 * 注意该表没有 deleted 列：明细采用「全量替换」维护（先删旧行再插新行），不做逻辑删除。
 * 唯一键 (inbound_id, line_no) 保证同一入库单内行号不重复。
 */
@Data
@TableName("pur_inbound_line")
public class PurInboundLine {

    /** 主键，雪花 ID，对外序列化为字符串 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属入库单 ID，指向 pur_inbound.id */
    private Long inboundId;

    /** 物料 ID，指向 erp_md.md_material.id，跨库只存 ID 不建外键 */
    private Long materialId;

    /** 本次入库数量 */
    private BigDecimal qty;

    /** 入库未税单价，默认取采购订单行单价，允许按实际到货调整 */
    private BigDecimal price;

    /** 行金额（未税）：qty × price，保存时由后端计算写入，保留 2 位 */
    private BigDecimal amount;

    /** 来源采购订单行 ID，指向 pur_order_line.id，审核入库时据此回写已入库数量；0 表示无来源 */
    private Long sourceLineId;

    /** 货位 ID，指向 erp_md.md_location.id，0 表示不指定货位 */
    private Long locationId;

    /** 行号，从 1 开始，保证明细展示顺序稳定 */
    private Integer lineNo;
}
