package com.zhiyun.erp.platform.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 角色详情返回体，包含已关联的菜单 ID。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class RoleDetailVO extends RoleVO {

    private static final long serialVersionUID = 1L;

    /** 已授权的菜单 ID 列表 */
    private List<Long> menuIds;
}
