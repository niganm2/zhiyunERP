package com.zhiyun.erp.inventory.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 库存台账（erp_inv.inv_stock_txn）。
 * 每次出入库写一行，只增不改；唯一键 (biz_type, biz_doc_no, line_no) 保证同一单据同一行只过账一次。
 */
@Data
@TableName("inv_stock_txn")
public class InvStockTxn {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 台账流水号，TX + yyyyMMdd + 4 位流水，由 Redis INCR 生成，仅用于展示追溯 */
    private String txnNo;

    /** 业务类型：1 采购入库 */
    private Integer bizType;

    /** 业务单据号（采购入库单号） */
    private String bizDocNo;

    /** 业务单据行号，与单据明细行一一对应 */
    private Integer lineNo;

    /** 出入库方向：1 入库 2 出库 */
    private Integer direction;

    /** 本次变动数量（始终为正数，方向由 direction 表示） */
    private BigDecimal qty;

    /** 变动前库存数量 */
    private BigDecimal qtyBefore;

    /** 变动后库存数量 */
    private BigDecimal qtyAfter;

    /** 本次入库单价（未税） */
    private BigDecimal unitCost;

    /** 本次变动金额 = 数量 × 单价，保留 2 位小数 */
    private BigDecimal amount;

    /** 物料 ID */
    private Long materialId;

    /** 仓库 ID */
    private Long warehouseId;

    /** 货位 ID，0 表示不区分货位 */
    private Long locationId;

    /** 操作人，未接入登录时由调用方传入标识 */
    private String operator;

    /** 备注，数据库默认空串，插入时补空串避免 null */
    private String remark;

    /** 记账时间，由数据库 DEFAULT CURRENT_TIMESTAMP 填充 */
    private LocalDateTime createTime;
}
