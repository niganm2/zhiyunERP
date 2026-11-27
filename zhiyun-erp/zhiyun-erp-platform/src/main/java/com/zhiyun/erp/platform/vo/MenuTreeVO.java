package com.zhiyun.erp.platform.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.ArrayList;
import java.util.List;

/**
 * 菜单树节点，用于后台菜单管理树形展示。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MenuTreeVO extends MenuVO {

    private static final long serialVersionUID = 1L;

    /** 子菜单，默认空集合，前端可直接遍历 */
    private List<MenuTreeVO> children = new ArrayList<>();
}
