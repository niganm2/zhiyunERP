package com.zhiyun.erp.production.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 生产领料单（erp_prd.prd_material_issue）：按工单领用原材料。
 * 状态机：0 草稿 → 1 已领料（终态，审核时扣减库存并累加工单行已领用数量）。
 */
@Data
@TableName("prd_material_issue")
public class PrdMaterialIssue {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 领料单号，唯一，格式 MI + yyyyMMdd + 4 位流水 */
    private String issueNo;

    /** 来源生产工单 ID */
    private Long workOrderId;

    /** 领料仓库 ID（原材料所在仓库） */
    private Long warehouseId;

    /** 领料日期 */
    private LocalDate issueDate;

    /** 状态：0 草稿 / 1 已领料 */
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
