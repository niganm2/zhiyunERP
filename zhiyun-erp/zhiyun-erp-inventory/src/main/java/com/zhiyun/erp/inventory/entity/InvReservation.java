package com.zhiyun.erp.inventory.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 库存预占记录（erp_inv.inv_reservation）。
 * 唯一键 (biz_type, biz_doc_no, line_no) 保证同一单据行只预占一次。
 * qty 语义为「剩余预占量」：出库核销时递减，归 0 置已核销；整单释放后置已释放。
 */
@Data
@TableName("inv_reservation")
public class InvReservation {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 业务类型：1 销售订单预占 */
    private Integer bizType;

    /** 业务单据号（销售订单号） */
    private String bizDocNo;

    /** 单据行号（销售订单行号），从 1 开始 */
    private Integer lineNo;

    /** 物料 ID */
    private Long materialId;

    /** 预占仓库 ID */
    private Long warehouseId;

    /** 货位 ID：预占阶段不指定货位，固定 0；出库时才确定货位 */
    private Long locationId;

    /** 剩余预占量：创建时 = 预占数量，出库核销时递减 */
    private BigDecimal qty;

    /** 状态：0 生效中 / 1 已核销（全部出完） / 2 已释放（单据关闭） */
    private Integer status;

    /** 过期时间：预留自动释放能力，当前由单据生命周期显式核销/释放 */
    private LocalDateTime expireTime;

    /** 核销 / 释放时间 */
    private LocalDateTime confirmTime;

    /** 创建时间，由数据库默认值填充 */
    private LocalDateTime createTime;

    /** 更新时间，由数据库 ON UPDATE 自动维护 */
    private LocalDateTime updateTime;
}
