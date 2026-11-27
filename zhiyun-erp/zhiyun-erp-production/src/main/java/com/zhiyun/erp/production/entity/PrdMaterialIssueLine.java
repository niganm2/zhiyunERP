package com.zhiyun.erp.production.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 领料单明细（erp_prd.prd_material_issue_line）：一行 = 本次领用的一个物料。
 * 无逻辑删除字段，随领料单明细全量替换。
 */
@Data
@TableName("prd_material_issue_line")
public class PrdMaterialIssueLine {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属领料单 ID */
    private Long issueId;

    /** 领用物料 ID */
    private Long materialId;

    /** 本次领用数量 */
    private BigDecimal qty;

    /** 来源工单用料行 ID：审核时据此累加 issued_qty 并校验不超需求 */
    private Long sourceLineId;

    /** 领料货位 ID：0 表示不指定，由库存服务按物料 + 仓库匹配 */
    private Long locationId;

    /** 行号，从 1 开始，领料单内唯一 */
    private Integer lineNo;
}
