package com.zhiyun.erp.platform.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 菜单与按钮权限，对应表 sys_menu（erp_sys 库）。
 */
@Data
@TableName("sys_menu")
public class SysMenu {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 父菜单 ID，0 表示顶级 */
    private Long parentId;

    /** 菜单名称 */
    private String menuName;

    /** 类型：M 目录 C 菜单 F 按钮 */
    private String menuType;

    /** 前端路由路径 */
    private String path;

    /** 前端组件路径 */
    private String component;

    /** 权限标识，如 system:user:list */
    private String perms;

    /** 图标 */
    private String icon;

    /** 排序号，越小越靠前 */
    private Integer sort;

    /** 是否显示：1 显示 0 隐藏 */
    private Integer visible;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    /** 逻辑删除标记：0 未删除 1 已删除 */
    @TableLogic
    private Integer deleted;

    /** 创建人 ID */
    private Long createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 ID */
    private Long updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
