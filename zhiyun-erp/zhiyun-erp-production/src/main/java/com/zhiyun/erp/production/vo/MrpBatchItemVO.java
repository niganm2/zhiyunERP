package com.zhiyun.erp.production.vo;

import lombok.Data;

/**
 * MRP 批量转单的单条结果。
 * 批量转工单时逐条返回成功或失败原因；批量转采购单时整批共享同一个采购订单号。
 */
@Data
public class MrpBatchItemVO {

    /** MRP 建议行 ID */
    private Long suggestionId;

    /** 物料编码，便于前端直接展示失败明细 */
    private String materialCode;

    /** 物料名称 */
    private String materialName;

    /** 是否转单成功 */
    private Boolean success;

    /** 生成的单据号：工单号或采购订单号 */
    private String docNo;

    /** 失败原因；成功时为空 */
    private String message;
}
