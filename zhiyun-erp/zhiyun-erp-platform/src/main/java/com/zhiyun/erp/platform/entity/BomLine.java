package com.zhiyun.erp.platform.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * BOM 明细行：一个 BOM 下的一行子件用量。
 * 表里没有 deleted 字段：修改 BOM 时明细按「全量替换」处理，直接物理删除重建，
 * 因此不需要逻辑删除，也不会触发全局 logic-delete 条件。
 */
@Data
@TableName("md_bom_line")
public class BomLine {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属 BOM 主表 ID，指向 md_bom.id */
    private Long bomId;

    /** 子件物料 ID，指向 md_material.id */
    private Long materialId;

    /** 单位用量：做 1 个父件需要多少子件（含精度 4 位小数） */
    private BigDecimal qtyPer;

    /** 损耗率，0~1 之间的小数，如 0.05 表示 5% */
    private BigDecimal lossRate;

    /** 行号，用于展示顺序 */
    private Integer lineNo;

    /** 行备注 */
    private String remark;
}
