package com.zhiyun.erp.trade.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 应收单分页查询入参。
 */
@Data
public class FinReceivableQuery {

    /** 关键字：应收单号模糊匹配 */
    private String keyword;

    /** 客户 ID */
    private Long customerId;

    /** 状态：0 未收款 / 1 部分收款 / 2 已收清 / 3 已作废 */
    private Integer status;

    /** 页码，从 1 开始 */
    @Min(value = 1, message = "页码最小为 1")
    private Integer pageNo = 1;

    /** 每页条数，上限 500 */
    @Min(value = 1, message = "每页条数最小为 1")
    @Max(value = 500, message = "每页条数最大为 500")
    private Integer pageSize = 10;
}
