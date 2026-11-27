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
 * 销售订单主表（erp_trade.sal_order）。
 * 明细行在 {@link SalOrderLine} 中，本表只存头部信息与合计数量 / 金额。
 */
@Data
@TableName("sal_order")
public class SalOrder {

    /** 主键，雪花 ID，对外序列化为字符串 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 销售单号，业务唯一，格式 SO + yyyyMMdd + 4 位流水，由 Redis INCR 生成 */
    private String orderNo;

    /** 客户 ID，指向 erp_md.md_customer.id，跨库只存 ID 不建外键 */
    private Long customerId;

    /** 下单日期 */
    private LocalDate orderDate;

    /** 要求交货日期，可为空 */
    private LocalDate deliveryDate;

    /** 发货仓库：审核时选定并做库存预占，关闭时据此释放；0 表示未审核 */
    private Long warehouseId;

    /** 合计数量：所有明细行 qty 之和，保存时由后端汇总，前端不可直接写 */
    private BigDecimal totalQty;

    /** 合计金额（未税）：所有明细行 amount 之和，保存时由后端汇总 */
    private BigDecimal totalAmount;

    /** 信用校验标记：0 未校验 / 1 已校验通过，审核时按客户信用额度校验后置 1 */
    private Integer creditCheckFlag;

    /** 状态：0 草稿 / 1 已审核 / 2 部分出库 / 3 已完成 / 4 已关闭 */
    private Integer status;

    /** 备注，数据库默认空串，保存时若为 null 需补空串 */
    private String remark;

    /** 逻辑删除标记：0 未删除 1 已删除 */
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
