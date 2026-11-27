package com.zhiyun.erp.platform.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 物料分类树节点。
 */
@Data
public class CategoryNodeVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 分类 ID */
    private Long id;

    /** 上级分类 ID，0 表示根节点 */
    private Long parentId;

    /** 分类编码 */
    private String categoryCode;

    /** 分类名称 */
    private String categoryName;

    /** 显示排序 */
    private Integer sort;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    /** 子节点，默认空集合，前端可直接遍历 */
    private List<CategoryNodeVO> children = new ArrayList<>();
}
