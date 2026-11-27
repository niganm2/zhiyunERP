package com.zhiyun.erp.production.vo;

import lombok.Data;

import java.util.List;

/**
 * 按供应商分组批量转采购单结果。
 * 每个供应商独立事务，允许部分供应商成功，未匹配供应商的建议会单独列为失败组。
 */
@Data
public class MrpSupplierBatchResultVO {

    /** 供应商分组数 */
    private Integer groupCount;

    /** 成功生成采购订单的供应商组数 */
    private Integer successGroupCount;

    /** 失败的供应商组数 */
    private Integer failGroupCount;

    /** 成功转单的建议行数 */
    private Integer successCount;

    /** 转单失败的建议行数 */
    private Integer failCount;

    /** 各供应商分组结果 */
    private List<MrpSupplierGroupVO> groups;
}
