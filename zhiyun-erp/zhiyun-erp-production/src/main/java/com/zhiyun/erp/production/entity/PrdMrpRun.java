package com.zhiyun.erp.production.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * MRP 运算批次（erp_prd.prd_mrp_run）。
 * 每次执行 MRP 运算都会生成一条批次记录，明细建议保存在 prd_mrp_suggestion 中。
 * 批次记录只追加、不修改，用于历史查询与追溯。
 */
@Data
@TableName("prd_mrp_run")
public class PrdMrpRun {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 运算单号，唯一，格式 MRP + yyyyMMdd + 4 位流水 */
    private String runNo;

    /** 运算日期 */
    private LocalDate planDate;

    /** 需求截止日期：只纳入交货日期不晚于该日期的销售订单；为空表示不限 */
    private LocalDate dateTo;

    /** 是否扣减库存：1 是 / 0 否 */
    private Integer useStock;

    /** 是否扣减已预占量：1 是 / 0 否 */
    private Integer useReserved;

    /** 参与运算的销售订单数 */
    private Integer demandOrderCount;

    /** 参与运算的需求行数 */
    private Integer demandCount;

    /** 建议总条数 */
    private Integer suggestionCount;

    /** 采购建议条数 */
    private Integer purchaseCount;

    /** 生产建议条数 */
    private Integer produceCount;

    /** 创建人 ID：未接入登录时固定 0 */
    private Long createBy;

    /** 创建时间，数据库默认值填充 */
    private LocalDateTime createTime;
}
