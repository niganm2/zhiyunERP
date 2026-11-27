package com.zhiyun.erp.production.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * MRP 建议明细（erp_prd.prd_mrp_suggestion）。
 * 一条记录对应一个物料在某个运算批次中的采购 / 生产建议。
 * 转单成功后回写 convert_status / convert_type / convert_doc_no，防止同批次重复转单。
 */
@Data
@TableName("prd_mrp_suggestion")
public class PrdMrpSuggestion {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属运算批次 ID */
    private Long runId;

    /** 批次内行号，从 1 开始 */
    private Integer lineNo;

    /** 需求层级：0 独立需求（销售订单），1+ BOM 展开层级 */
    private Integer level;

    /** 物料 ID */
    private Long materialId;

    /** 物料编码 */
    private String materialCode;

    /** 物料名称 */
    private String materialName;

    /** 规格型号 */
    private String spec;

    /** 计量单位 */
    private String unitName;

    /** 毛需求数量 */
    private BigDecimal demandQty;

    /** 现有库存数量（跨仓库合计） */
    private BigDecimal stockQty;

    /** 已预占数量（跨仓库合计） */
    private BigDecimal reservedQty;

    /** 可用量 = 现有量 − 已预占量 */
    private BigDecimal availableQty;

    /** 建议数量（净需求） */
    private BigDecimal suggestQty;

    /** 建议类型：1 采购建议 / 2 生产建议 */
    private Integer suggestType;

    /** 命中的 BOM 编码：生产建议时返回，采购建议为空 */
    private String bomCode;

    /** 需求来源：销售单号或「由 XX 展开」，多个来源用逗号拼接 */
    private String source;

    /** 建议供应商 ID：按供应商价格取最新生效价，0 表示未匹配 */
    private Long supplierId;

    /** 建议供应商名称 */
    private String supplierName;

    /** 建议未税单价（来自供应商价格） */
    private BigDecimal suggestPrice;

    /** 建议税率（来自供应商价格，小数形式） */
    private BigDecimal taxRate;

    /** 转单状态：0 未转单 / 1 已转单 */
    private Integer convertStatus;

    /** 转单类型：1 转采购订单 / 2 转生产工单 */
    private Integer convertType;

    /** 转单生成的单据号，例如 PO202611090001 / WO202611090001 */
    private String convertDocNo;

    /** 转单时间 */
    private LocalDateTime convertTime;
}
