package com.zhiyun.erp.platform.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 供应商价格分页查询入参。
 */
@Data
public class SupplierPriceQuery {

    /** 供应商 ID，精确匹配 */
    private Long supplierId;

    /** 关键字：物料编码 / 物料名称 模糊匹配 */
    private String keyword;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    /** 页码，从 1 开始 */
    @Min(value = 1, message = "页码最小为 1")
    private Integer pageNo = 1;

    /** 每页条数，上限 500 */
    @Min(value = 1, message = "每页条数最小为 1")
    @Max(value = 500, message = "每页条数最大为 500")
    private Integer pageSize = 10;
}
