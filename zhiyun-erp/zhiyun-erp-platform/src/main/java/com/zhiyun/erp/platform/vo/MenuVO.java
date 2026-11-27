package com.zhiyun.erp.platform.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 菜单列表 / 详情返回体。
 */
@Data
public class MenuVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 菜单 ID */
    private Long id;

    /** 父级菜单 ID，0 表示根节点 */
    private Long parentId;

    /** 菜单名称 */
    private String menuName;

    /** 菜单类型：M 目录 / C 菜单 / F 按钮 */
    private String menuType;

    /** 路由地址 */
    private String path;

    /** 前端组件路径 */
    private String component;

    /** 权限标识 */
    private String perms;

    /** 菜单图标 */
    private String icon;

    /** 显示排序 */
    private Integer sort;

    /** 是否显示：1 显示 0 隐藏 */
    private Integer visible;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
