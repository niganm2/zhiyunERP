package com.zhiyun.erp.platform.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 前端动态路由返回体，结构对齐 vue-router / react-router 约定。
 */
@Data
public class MenuRouteVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 菜单 ID */
    private Long id;

    /** 父级菜单 ID */
    private Long parentId;

    /** 路由 name，同菜单名称 */
    private String name;

    /** 路由 path */
    private String path;

    /** 前端组件路径 */
    private String component;

    /** 重定向路径 */
    private String redirect;

    /** 路由元信息 */
    private RouteMeta meta;

    /** 子路由 */
    private List<MenuRouteVO> children = new ArrayList<>();

    /**
     * 路由元信息，供前端菜单渲染 / 权限判断使用。
     */
    @Data
    public static class RouteMeta implements Serializable {

        private static final long serialVersionUID = 1L;

        /** 菜单标题 */
        private String title;

        /** 菜单图标 */
        private String icon;

        /** 是否在侧边栏隐藏（visible=0 时为 true） */
        private boolean hidden;

        /** 权限标识，前端按钮级权限判断用 */
        private String permission;
    }
}
