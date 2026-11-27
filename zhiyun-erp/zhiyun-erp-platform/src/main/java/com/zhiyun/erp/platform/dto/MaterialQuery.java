package com.zhiyun.erp.platform.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 物料分页查询入参。
 */
@Data
public class MaterialQuery {

    /** 关键字：物料编码 / 物料名称 模糊匹配 */
    private String keyword;

    /** 分类 ID，精确匹配 */
    private Long categoryId;

    /** 物料类型：1 原材料 2 半成品 3 成品 4 外购件 */
    private Integer materialType;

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
