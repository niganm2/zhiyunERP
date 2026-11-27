package com.zhiyun.erp.platform.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 菜单新增 / 修改入参。
 * 新增时不传 id；修改时 id 必传。根节点 parentId 传 0。
 */
@Data
public class MenuSaveDTO {

    /** 主键：新增时不传，修改时必传 */
    private Long id;

    /** 父级菜单 ID，根节点传 0 */
    @NotNull(message = "父级菜单不能为空")
    private Long parentId;

    /** 菜单名称 */
    @NotBlank(message = "菜单名称不能为空")
    private String menuName;

    /** 菜单类型：M 目录 / C 菜单 / F 按钮 */
    @NotBlank(message = "菜单类型不能为空")
    private String menuType;

    /** 路由地址（菜单 / 目录使用） */
    private String path;

    /** 前端组件路径（菜单使用） */
    private String component;

    /** 权限标识，如 sys:role:add（按钮使用） */
    private String perms;

    /** 菜单图标 */
    private String icon;

    /** 显示排序，默认 0 */
    private Integer sort = 0;

    /** 是否显示：1 显示 0 隐藏，默认 1 */
    @Min(value = 0, message = "显示状态只能为 0 或 1")
    @Max(value = 1, message = "显示状态只能为 0 或 1")
    private Integer visible = 1;

    /** 状态：1 启用 0 停用，默认 1 */
    @Min(value = 0, message = "状态只能为 0 或 1")
    @Max(value = 1, message = "状态只能为 0 或 1")
    private Integer status = 1;
}
