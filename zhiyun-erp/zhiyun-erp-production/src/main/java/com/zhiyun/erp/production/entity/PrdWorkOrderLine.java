package com.zhiyun.erp.production.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 工单用料明细（erp_prd.prd_work_order_line）：一条记录 = 生产该工单需要领用的一个物料。
 * 无逻辑删除字段，随工单明细全量替换。
 */
@Data
@TableName("prd_work_order_line")
public class PrdWorkOrderLine {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属工单 ID */
    private Long workOrderId;

    /** 用料物料 ID */
    private Long materialId;

    /** 需求数量（按 BOM 用量或手工填写） */
    private BigDecimal requireQty;

    /** 已领用数量：领料单审核时累加，不可超过需求数量 */
    private BigDecimal issuedQty;

    /** 行号，从 1 开始，工单内唯一 */
    private Integer lineNo;
}
