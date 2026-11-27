package com.zhiyun.erp.production.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 生产工单（erp_prd.prd_work_order）。
 * 工单指定「生产什么、生产多少」，用料明细在 prd_work_order_line 中维护。
 * 状态机：0 草稿 → 1 已下达 → 2 生产中（已领料/部分完工） → 3 已完工；1/2 可关闭为 4。
 */
@Data
@TableName("prd_work_order")
public class PrdWorkOrder {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 工单号，唯一，格式 WO + yyyyMMdd + 4 位流水 */
    private String woNo;

    /** 产出物料 ID（要生产的成品 / 半成品） */
    private Long materialId;

    /** BOM 版本 ID：当前阶段简化为手填用料明细，0 表示未关联 BOM */
    private Long bomId;

    /** 计划生产数量 */
    private BigDecimal planQty;

    /** 已完工入库数量：完工单入库时累加，达到计划数量则工单完工 */
    private BigDecimal finishedQty;

    /** 计划开工日期 */
    private LocalDate planStart;

    /** 计划完工日期 */
    private LocalDate planEnd;

    /** 实际开工时间：首次领料时写入 */
    private LocalDateTime actualStart;

    /** 实际完工时间：工单完工时写入 */
    private LocalDateTime actualEnd;

    /** 状态：0 草稿 / 1 已下达 / 2 生产中 / 3 已完工 / 4 已关闭 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 逻辑删除：0 正常 / 1 已删除 */
    @TableLogic
    private Integer deleted;

    /** 创建人 ID：未接入登录时固定 0 */
    private Long createBy;

    /** 创建时间，数据库默认值填充 */
    private LocalDateTime createTime;

    /** 更新人 ID */
    private Long updateBy;

    /** 更新时间，数据库自动维护 */
    private LocalDateTime updateTime;
}
