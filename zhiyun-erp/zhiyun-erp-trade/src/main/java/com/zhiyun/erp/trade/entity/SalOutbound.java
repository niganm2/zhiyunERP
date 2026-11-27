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
 * 销售出库单主表（erp_trade.sal_outbound）。
 * 明细行在 {@link SalOutboundLine} 中；审核出库时扣减库存并回写销售订单已出库数量。
 */
@Data
@TableName("sal_outbound")
public class SalOutbound {

    /** 主键，雪花 ID，对外序列化为字符串 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 出库单号，业务唯一，格式 SO-OUT + yyyyMMdd + 4 位流水，由 Redis INCR 生成 */
    private String outboundNo;

    /** 来源销售订单号，为空表示手工出库；由后端按来源订单补齐，不接收前端值 */
    private String sourceDocNo;

    /** 客户 ID，指向 erp_md.md_customer.id；来源订单出库时取订单客户 */
    private Long customerId;

    /** 发货仓库 ID，指向 erp_md.md_warehouse.id */
    private Long warehouseId;

    /** 出库日期 */
    private LocalDate outboundDate;

    /** 合计数量：所有明细行 qty 之和，保存时由后端汇总 */
    private BigDecimal totalQty;

    /** 合计销售金额（未税）：所有明细行 amount 之和 */
    private BigDecimal totalAmount;

    /** 合计出库成本：审核时按库存移动加权均价计算，用于毛利分析 */
    private BigDecimal totalCost;

    /** 状态：0 草稿 / 1 已出库（终态） */
    private Integer status;

    /** 备注，数据库默认空串 */
    private String remark;

    /** 逻辑删除标记：0 未删除 1 已删除 */
    @TableLogic
    private Integer deleted;

    /** 创建人 ID，当前阶段固定为 0 */
    private Long createBy;

    /** 创建时间，由数据库 DEFAULT CURRENT_TIMESTAMP 填充 */
    private LocalDateTime createTime;

    /** 更新人 ID，当前阶段固定为 0 */
    private Long updateBy;

    /** 更新时间，由数据库 ON UPDATE CURRENT_TIMESTAMP 自动维护 */
    private LocalDateTime updateTime;
}
