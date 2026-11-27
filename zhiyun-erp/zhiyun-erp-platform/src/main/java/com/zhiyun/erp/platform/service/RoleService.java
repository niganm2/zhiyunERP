package com.zhiyun.erp.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.platform.dto.RoleQuery;
import com.zhiyun.erp.platform.dto.RoleSaveDTO;
import com.zhiyun.erp.platform.entity.SysRole;
import com.zhiyun.erp.platform.entity.SysRoleMenu;
import com.zhiyun.erp.platform.entity.SysUserRole;
import com.zhiyun.erp.platform.mapper.SysMenuMapper;
import com.zhiyun.erp.platform.mapper.SysRoleMapper;
import com.zhiyun.erp.platform.mapper.SysRoleMenuMapper;
import com.zhiyun.erp.platform.mapper.SysUserRoleMapper;
import com.zhiyun.erp.platform.vo.RoleDetailVO;
import com.zhiyun.erp.platform.vo.RoleOptionVO;
import com.zhiyun.erp.platform.vo.RoleVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 角色服务：分页查询、下拉列表、详情、增删改、启停、菜单授权。
 */
@Service
@RequiredArgsConstructor
public class RoleService {

    private static final String ADMIN_ROLE_KEY = "admin";

    private final SysRoleMapper roleMapper;
    private final SysRoleMenuMapper roleMenuMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysMenuMapper menuMapper;

    /**
     * 分页查询角色列表。
     */
    public PageResult<RoleVO> page(RoleQuery query) {
        LambdaQueryWrapper<SysRole> wrapper = new LambdaQueryWrapper<SysRole>()
                .orderByAsc(SysRole::getSort)
                .orderByAsc(SysRole::getId);
        if (query.getKeyword() != null && !query.getKeyword().isBlank()) {
            String kw = "%" + escapeLike(query.getKeyword().trim()) + "%";
            wrapper.and(w -> w.like(SysRole::getRoleKey, kw).or().like(SysRole::getRoleName, kw));
        }
        if (query.getStatus() != null) {
            wrapper.eq(SysRole::getStatus, query.getStatus());
        }

        Page<SysRole> page = roleMapper.selectPage(
                new Page<>(query.getPageNo(), query.getPageSize()), wrapper);

        List<RoleVO> records = page.getRecords().stream().map(this::toVO).toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), records);
    }

    /**
     * 启用角色下拉选项。
     */
    public List<RoleOptionVO> listEnabled() {
        return roleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                        .eq(SysRole::getStatus, 1)
                        .orderByAsc(SysRole::getSort)
                        .orderByAsc(SysRole::getId))
                .stream()
                .map(r -> {
                    RoleOptionVO vo = new RoleOptionVO();
                    vo.setId(r.getId());
                    vo.setRoleKey(r.getRoleKey());
                    vo.setRoleName(r.getRoleName());
                    return vo;
                })
                .toList();
    }

    /**
     * 角色详情，包含已授权菜单 ID 列表。
     */
    public RoleDetailVO detail(Long id) {
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "角色不存在或已删除");
        }
        List<Long> menuIds = roleMenuMapper.selectList(
                        new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getRoleId, id))
                .stream()
                .map(SysRoleMenu::getMenuId)
                .toList();

        RoleDetailVO vo = new RoleDetailVO();
        vo.setId(role.getId());
        vo.setRoleKey(role.getRoleKey());
        vo.setRoleName(role.getRoleName());
        vo.setDataScope(role.getDataScope());
        vo.setSort(role.getSort());
        vo.setStatus(role.getStatus());
        vo.setRemark(role.getRemark());
        vo.setCreateTime(role.getCreateTime());
        vo.setUpdateTime(role.getUpdateTime());
        vo.setMenuIds(menuIds);
        return vo;
    }

    /**
     * 新增角色。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(RoleSaveDTO dto) {
        checkRoleKeyUnique(dto.getRoleKey(), null);

        SysRole role = new SysRole();
        role.setRoleKey(dto.getRoleKey().trim());
        role.setRoleName(dto.getRoleName().trim());
        role.setDataScope(dto.getDataScope() == null ? 1 : dto.getDataScope());
        role.setSort(dto.getSort() == null ? 0 : dto.getSort());
        role.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        role.setRemark(dto.getRemark());
        roleMapper.insert(role);

        if (dto.getMenuIds() != null) {
            batchInsertRoleMenu(role.getId(), dto.getMenuIds());
        }
        return role.getId();
    }

    /**
     * 修改角色：roleKey 唯一性排除自身；菜单关联全量覆盖。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(RoleSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "修改角色时 id 不能为空");
        }
        if (roleMapper.selectById(dto.getId()) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "角色不存在或已删除");
        }
        checkRoleKeyUnique(dto.getRoleKey(), dto.getId());

        SysRole role = new SysRole();
        role.setId(dto.getId());
        role.setRoleKey(dto.getRoleKey().trim());
        role.setRoleName(dto.getRoleName().trim());
        role.setDataScope(dto.getDataScope());
        role.setSort(dto.getSort());
        role.setStatus(dto.getStatus());
        role.setRemark(dto.getRemark());
        roleMapper.updateById(role);

        if (dto.getMenuIds() != null) {
            roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>()
                    .eq(SysRoleMenu::getRoleId, dto.getId()));
            batchInsertRoleMenu(dto.getId(), dto.getMenuIds());
        }
    }

    /**
     * 启用 / 停用角色。admin 角色禁止停用。
     */
    public void changeStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态只能是 0（停用）或 1（启用）");
        }
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "角色不存在或已删除");
        }
        if (ADMIN_ROLE_KEY.equals(role.getRoleKey()) && status == 0) {
            throw new BusinessException(ResultCode.FORBIDDEN, "超级管理员角色禁止停用");
        }

        SysRole update = new SysRole();
        update.setId(id);
        update.setStatus(status);
        roleMapper.updateById(update);
    }

    /**
     * 单独调整角色菜单：全量覆盖，校验所有 menuId 存在。
     */
    @Transactional(rollbackFor = Exception.class)
    public void changeMenus(Long id, List<Long> menuIds) {
        if (roleMapper.selectById(id) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "角色不存在或已删除");
        }
        if (menuIds != null && !menuIds.isEmpty()) {
            Set<Long> missing = menuIds.stream().collect(Collectors.toSet());
            menuMapper.selectBatchIds(missing).stream()
                    .forEach(m -> missing.remove(m.getId()));
            if (!missing.isEmpty()) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "菜单不存在：" + missing);
            }
        }
        roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>()
                .eq(SysRoleMenu::getRoleId, id));
        if (menuIds != null && !menuIds.isEmpty()) {
            batchInsertRoleMenu(id, menuIds);
        }
    }

    /**
     * 删除角色：逻辑删除 role，同时物理删除 role_menu / user_role 关联。
     * admin 角色禁止删除。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "角色不存在或已删除");
        }
        if (ADMIN_ROLE_KEY.equals(role.getRoleKey())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "超级管理员角色禁止删除");
        }
        // 检查是否有用户正在使用该角色
        Long userCount = userRoleMapper.selectCount(
                new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getRoleId, id));
        if (userCount != null && userCount > 0) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "该角色已分配给 " + userCount + " 个用户，请先移除关联后再删除");
        }
        roleMapper.deleteById(id);
        roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>()
                .eq(SysRoleMenu::getRoleId, id));
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getRoleId, id));
    }

    // ==================== 私有方法 ====================

    private RoleVO toVO(SysRole role) {
        RoleVO vo = new RoleVO();
        vo.setId(role.getId());
        vo.setRoleKey(role.getRoleKey());
        vo.setRoleName(role.getRoleName());
        vo.setDataScope(role.getDataScope());
        vo.setSort(role.getSort());
        vo.setStatus(role.getStatus());
        vo.setRemark(role.getRemark());
        vo.setCreateTime(role.getCreateTime());
        vo.setUpdateTime(role.getUpdateTime());
        return vo;
    }

    private void checkRoleKeyUnique(String roleKey, Long selfId) {
        LambdaQueryWrapper<SysRole> wrapper = new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getRoleKey, roleKey.trim());
        if (selfId != null) {
            wrapper.ne(SysRole::getId, selfId);
        }
        if (roleMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "角色标识 " + roleKey + " 已存在");
        }
    }

    private void batchInsertRoleMenu(Long roleId, List<Long> menuIds) {
        List<SysRoleMenu> batch = new ArrayList<>();
        for (Long menuId : menuIds) {
            SysRoleMenu rm = new SysRoleMenu();
            rm.setRoleId(roleId);
            rm.setMenuId(menuId);
            batch.add(rm);
        }
        for (SysRoleMenu rm : batch) {
            roleMenuMapper.insert(rm);
        }
    }

    /**
     * LIKE 通配符转义：把用户输入中的 % _ \ 转成字面量。
     */
    private static String escapeLike(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return keyword;
        }
        return keyword.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
