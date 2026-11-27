package com.zhiyun.erp.production.vo;

import lombok.Data;

import java.util.List;

/**
 * MRP 批量转单结果。
 * 批量转工单时允许部分成功；批量转采购单时整批成功或整批失败，docNo 为生成的采购订单号。
 */
@Data
public class MrpBatchResultVO {

    /** 成功条数 */
    private Integer successCount;

    /** 失败条数 */
    private Integer failCount;

    /** 批量采购时生成的采购订单号；批量工单时为空（单号见各明细行） */
    private String docNo;

    /** 逐条结果 */
    private List<MrpBatchItemVO> items;
}
