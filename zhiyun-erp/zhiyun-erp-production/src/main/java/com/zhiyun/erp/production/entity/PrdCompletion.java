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
 * 完工入库单（erp_prd.prd_completion）：把工单产出的成品入库。
 * 状态机：0 草稿 → 1 已入库（终态，审核时增加库存并累加工单已完工数量）。
 */
@Data
@TableName("prd_completion")
public class PrdCompletion {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 完工单号，唯一，格式 PC + yyyyMMdd + 4 位流水 */
    private String completionNo;

    /** 来源生产工单 ID */
    private Long workOrderId;

    /** 入库仓库 ID（成品仓） */
    private Long warehouseId;

    /** 本次完工入库数量 */
    private BigDecimal qty;

    /** 单位成本：草稿为 0，审核入库时按整单材料成本 / 计划数量估算写入 */
    private BigDecimal unitCost;

    /** 入库成本合计 = 数量 × 单位成本 */
    private BigDecimal totalCost;

    /** 完工日期 */
    private LocalDate completeDate;

    /** 状态：0 草稿 / 1 已入库 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 逻辑删除：0 正常 / 1 已删除 */
    @TableLogic
    private Integer deleted;

    /** 创建人 ID */
    private Long createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 ID */
    private Long updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
