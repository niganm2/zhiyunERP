package com.zhiyun.erp.platform.service;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.platform.dto.LoginDTO;
import com.zhiyun.erp.platform.entity.SysMenu;
import com.zhiyun.erp.platform.entity.SysRole;
import com.zhiyun.erp.platform.entity.SysRoleMenu;
import com.zhiyun.erp.platform.entity.SysUser;
import com.zhiyun.erp.platform.entity.SysUserRole;
import com.zhiyun.erp.platform.mapper.SysMenuMapper;
import com.zhiyun.erp.platform.mapper.SysRoleMapper;
import com.zhiyun.erp.platform.mapper.SysRoleMenuMapper;
import com.zhiyun.erp.platform.mapper.SysUserMapper;
import com.zhiyun.erp.platform.mapper.SysUserRoleMapper;
import com.zhiyun.erp.platform.vo.LoginVO;
import com.zhiyun.erp.platform.vo.UserProfileVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 认证服务：登录、登出、拉取当前用户身份与权限。
 * <p>
 * 登录态由 Sa-Token 写入 Redis，其余业务服务的拦截器可直接识别同一令牌。
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    /** 超级管理员角色标识，拥有全部权限 */
    private static final String ROLE_ADMIN = "admin";

    /** 密码散列器，与初始化脚本中的 BCrypt 密文保持同一算法 */
    private static final BCryptPasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysMenuMapper menuMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRoleMenuMapper roleMenuMapper;

    /**
     * 账号密码登录。
     *
     * @param dto 登录名与密码
     * @return 令牌与身份信息
     */
    public LoginVO login(LoginDTO dto) {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, dto.getUsername()));
        // 用户名不存在与密码错误返回同一提示，避免枚举账号
        if (user == null || !PASSWORD_ENCODER.matches(dto.getPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "用户名或密码错误");
        }
        if (!Objects.equals(user.getStatus(), 1)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "该账号已停用，请联系管理员");
        }

        StpUtil.login(user.getId());
        StpUtil.getSession().set("username", user.getUsername());
        StpUtil.getSession().set("nickname", user.getNickname());

        LoginVO vo = new LoginVO();
        vo.setToken(StpUtil.getTokenValue());
        vo.setTokenName(SaManager.getConfig().getTokenName());
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setRoles(getRoleKeys(user.getId()));
        vo.setPermissions(getPermissions(user.getId(), vo.getRoles()));
        return vo;
    }

    /**
     * 当前登录用户档案。
     */
    public UserProfileVO profile() {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户不存在，请重新登录");
        }
        UserProfileVO vo = new UserProfileVO();
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setDeptId(user.getDeptId());
        vo.setRoles(getRoleKeys(userId));
        vo.setPermissions(getPermissions(userId, vo.getRoles()));
        return vo;
    }

    /**
     * 查询用户启用状态的角色标识。
     */
    public List<String> getRoleKeys(Long userId) {
        List<Long> roleIds = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                        .eq(SysUserRole::getUserId, userId))
                .stream().map(SysUserRole::getRoleId).toList();
        if (roleIds.isEmpty()) {
            return Collections.emptyList();
        }
        return roleMapper.selectBatchIds(roleIds).stream()
                .filter(role -> Objects.equals(role.getStatus(), 1))
                .map(SysRole::getRoleKey)
                .filter(StringUtils::hasText)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * 查询用户权限标识：超级管理员拥有全部启用菜单权限，其余角色按角色菜单关联取。
     */
    public List<String> getPermissions(Long userId, List<String> roleKeys) {
        List<SysMenu> menus;
        if (roleKeys.contains(ROLE_ADMIN)) {
            menus = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                    .eq(SysMenu::getStatus, 1));
        } else {
            List<Long> roleIds = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                            .eq(SysUserRole::getUserId, userId))
                    .stream().map(SysUserRole::getRoleId).toList();
            if (roleIds.isEmpty()) {
                return Collections.emptyList();
            }
            List<Long> menuIds = roleMenuMapper.selectList(new LambdaQueryWrapper<SysRoleMenu>()
                            .in(SysRoleMenu::getRoleId, roleIds))
                    .stream().map(SysRoleMenu::getMenuId).distinct().toList();
            if (menuIds.isEmpty()) {
                return Collections.emptyList();
            }
            menus = menuMapper.selectBatchIds(menuIds);
        }
        return menus.stream()
                .filter(menu -> Objects.equals(menu.getStatus(), 1))
                .map(SysMenu::getPerms)
                .filter(StringUtils::hasText)
                .distinct()
                .collect(Collectors.toList());
    }
}
