package com.zhiyun.erp.production.vo;

import lombok.Data;

import java.util.List;

/**
 * 按供应商分组转采购单的单个供应商结果。
 * 同一供应商的建议合并为一张采购订单，成功时 docNo 为该订单号。
 */
@Data
public class MrpSupplierGroupVO {

    /** 供应商 ID；0 表示建议未匹配到默认供应商 */
    private Long supplierId;

    /** 供应商名称；未匹配时为空 */
    private String supplierName;

    /** 本组是否转单成功 */
    private Boolean success;

    /** 生成的采购订单号 */
    private String docNo;

    /** 成功说明或失败原因 */
    private String message;

    /** 本组包含的建议行结果 */
    private List<MrpBatchItemVO> items;
}
