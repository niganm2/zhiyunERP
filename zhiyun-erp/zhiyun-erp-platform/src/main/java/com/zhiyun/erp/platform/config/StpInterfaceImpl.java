package com.zhiyun.erp.platform.config;

import cn.dev33.satoken.stp.StpInterface;
import com.zhiyun.erp.platform.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Sa-Token 权限数据源：从数据库读取用户角色与权限标识。
 * 供后续 @SaCheckPermission / @SaCheckRole 注解与权限指令使用。
 * <p>
 * 超级管理员（admin 角色）返回通配符 "*"，Sa-Token 默认将 "*" 识别为全量权限，
 * 让 @SaCheckPermission 注解对 admin 自动放行，同时保持 AuthService.getPermissions
 * 返回的菜单级列表供前端渲染按钮使用。
 */
@Component
@RequiredArgsConstructor
public class StpInterfaceImpl implements StpInterface {

    /** 超级管理员角色标识，与 AuthService.ROLE_ADMIN 保持一致 */
    private static final String ROLE_ADMIN = "admin";

    /** Sa-Token 默认通配符，拥有即视为拥有全部权限 */
    private static final String PERM_WILDCARD = "*";

    private final AuthService authService;

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        Long userId = Long.valueOf(loginId.toString());
        List<String> roleKeys = authService.getRoleKeys(userId);
        if (roleKeys.contains(ROLE_ADMIN)) {
            // admin 直接返回通配符，跳过所有 @SaCheckPermission 校验
            return List.of(PERM_WILDCARD);
        }
        return authService.getPermissions(userId, roleKeys);
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        return authService.getRoleKeys(Long.valueOf(loginId.toString()));
    }
}
