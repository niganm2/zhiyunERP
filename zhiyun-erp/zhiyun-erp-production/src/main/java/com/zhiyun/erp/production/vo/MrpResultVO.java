package com.zhiyun.erp.production.vo;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * MRP 运算结果：统计信息 + 建议明细。
 */
@Data
public class MrpResultVO {

    /** 本次运算批次主键 */
    private Long runId;

    /** 本次运算单号，格式 MRP + yyyyMMdd + 4 位流水 */
    private String runNo;

    /** 运算日期 */
    private LocalDate planDate;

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

    /** 建议明细，按层级、物料编码排序 */
    private List<MrpSuggestionVO> suggestions;
}
