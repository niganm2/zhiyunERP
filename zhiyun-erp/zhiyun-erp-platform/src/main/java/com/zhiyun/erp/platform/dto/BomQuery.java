package com.zhiyun.erp.platform.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * BOM 列表查询参数。
 */
@Data
public class BomQuery {

    /** 关键字：模糊匹配 BOM 编码或产出物料名称 */
    private String keyword;

    /** 按产出物料（父件）精确筛选 */
    private Long materialId;

    /** 状态：1 启用 0 停用，不传表示全部 */
    private Integer status;

    /** 页码，从 1 开始 */
    @Min(value = 1, message = "页码不能小于 1")
    private Integer pageNo = 1;

    /** 每页条数，上限 500，防止恶意拉全表 */
    @Min(value = 1, message = "每页条数不能小于 1")
    @Max(value = 500, message = "每页条数不能超过 500")
    private Integer pageSize = 10;
}
