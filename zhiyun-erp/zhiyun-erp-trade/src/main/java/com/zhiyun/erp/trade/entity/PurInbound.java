package com.zhiyun.erp.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 采购入库单主表（erp_trade.pur_inbound）。
 * 明细行在 {@link PurInboundLine} 中，本表只存头部信息与合计数量金额。
 */
@Data
@TableName("pur_inbound")
public class PurInbound {

    /** 主键，雪花 ID，对外序列化为字符串 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 入库单号，业务唯一，格式 PI + yyyyMMdd + 4 位流水，由 Redis INCR 生成 */
    private String inboundNo;

    /** 来源单号：指回采购订单号，一张采购订单可分批多次入库；默认空串 */
    private String sourceDocNo;

    /** 供应商 ID，指向 erp_md.md_supplier.id，跨库只存 ID 不建外键 */
    private Long supplierId;

    /** 收货仓库 ID，指向 erp_md.md_warehouse.id */
    private Long warehouseId;

    /** 入库日期 */
    private LocalDate inboundDate;

    /** 合计数量：所有明细行 qty 之和，保存时由后端汇总，前端不可直接写 */
    private BigDecimal totalQty;

    /** 合计金额（未税）：所有明细行 amount 之和，保存时由后端汇总 */
    private BigDecimal totalAmount;

    /** 状态：0 草稿 / 1 已入库（终态，已入库不可修改删除） */
    private Integer status;

    /** 备注，数据库默认空串，保存时若为 null 需补空串 */
    private String remark;

    /** 逻辑删除标记：0 未删除 1 已删除，只有草稿可删 */
    @TableLogic
    private Integer deleted;

    /** 创建人 ID，当前阶段固定为 0（登录功能未接入） */
    private Long createBy;

    /** 创建时间，由数据库 DEFAULT CURRENT_TIMESTAMP 填充 */
    private LocalDateTime createTime;

    /** 更新人 ID，当前阶段固定为 0 */
    private Long updateBy;

    /** 更新时间，由数据库 ON UPDATE CURRENT_TIMESTAMP 自动维护 */
    private LocalDateTime updateTime;
}
