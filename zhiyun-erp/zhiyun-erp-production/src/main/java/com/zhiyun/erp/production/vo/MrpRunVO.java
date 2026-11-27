package com.zhiyun.erp.production.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * MRP 运算批次出参：列表只返回批次统计，详情额外返回建议明细。
 */
@Data
public class MrpRunVO {

    /** 批次主键 */
    private Long id;

    /** 运算单号 */
    private String runNo;

    /** 运算日期 */
    private LocalDate planDate;

    /** 需求截止日期 */
    private LocalDate dateTo;

    /** 是否扣减库存 */
    private Boolean useStock;

    /** 是否扣减已预占量 */
    private Boolean useReserved;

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

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 建议明细：仅详情接口返回 */
    private List<MrpSuggestionVO> suggestions;
}
