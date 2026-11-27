package com.zhiyun.erp.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 物料分类新增 / 修改入参。
 */
@Data
public class CategorySaveDTO {

    /** 主键；新增为空，修改必填 */
    private Long id;

    /** 上级分类 ID，0 或不传表示根节点 */
    private Long parentId;

    /** 分类编码，全局唯一 */
    @NotBlank(message = "分类编码不能为空")
    @Size(max = 64, message = "分类编码不能超过 64 个字符")
    private String categoryCode;

    /** 分类名称 */
    @NotBlank(message = "分类名称不能为空")
    @Size(max = 128, message = "分类名称不能超过 128 个字符")
    private String categoryName;

    /** 显示排序，越小越靠前，不传默认 0 */
    private Integer sort;

    /** 状态：1 启用 0 停用，不传默认 1 */
    private Integer status;
}
