package com.zhiyun.erp.platform.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.platform.dto.MenuSaveDTO;
import com.zhiyun.erp.platform.entity.SysMenu;
import com.zhiyun.erp.platform.entity.SysRole;
import com.zhiyun.erp.platform.entity.SysRoleMenu;
import com.zhiyun.erp.platform.entity.SysUserRole;
import com.zhiyun.erp.platform.mapper.SysMenuMapper;
import com.zhiyun.erp.platform.mapper.SysRoleMapper;
import com.zhiyun.erp.platform.mapper.SysRoleMenuMapper;
import com.zhiyun.erp.platform.mapper.SysUserRoleMapper;
import com.zhiyun.erp.platform.vo.MenuRouteVO;
import com.zhiyun.erp.platform.vo.MenuRouteVO.RouteMeta;
import com.zhiyun.erp.platform.vo.MenuTreeVO;
import com.zhiyun.erp.platform.vo.MenuVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 菜单管理服务：菜单树、路由、增删改查、状态切换。
 */
@Service
@RequiredArgsConstructor
public class MenuService {

    private static final String ROLE_ADMIN = "admin";
    private static final Long ROOT_PARENT_ID = 0L;
    private static final String MENU_TYPE_DIR = "M";
    private static final String MENU_TYPE_MENU = "C";
    private static final String MENU_TYPE_BUTTON = "F";
    private static final String LAYOUT = "Layout";

    private final SysMenuMapper menuMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRoleMapper roleMapper;
    private final SysRoleMenuMapper roleMenuMapper;

    // ==================== 查询 ====================

    /**
     * 查询全部未删除菜单（含停用），按 sort asc + id asc 内存构建树。
     */
    public List<MenuTreeVO> tree() {
        List<SysMenu> all = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                .orderByAsc(SysMenu::getSort)
                .orderByAsc(SysMenu::getId));
        return buildTree(all.stream().map(this::toTreeVO).toList());
    }

    /**
     * 查询启用菜单，构建树。
     */
    public List<MenuTreeVO> treeEnabled() {
        List<SysMenu> enabled = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                .eq(SysMenu::getStatus, 1)
                .orderByAsc(SysMenu::getSort)
                .orderByAsc(SysMenu::getId));
        return buildTree(enabled.stream().map(this::toTreeVO).toList());
    }

    /**
     * 当前登录用户的动态路由（前端菜单渲染 / 权限挂载）。
     * <p>超级管理员直接取全部启用目录与菜单；普通用户按角色菜单关联过滤。
     * F 按钮类型不进入路由树。
     */
    public List<MenuRouteVO> routes() {
        Long userId = StpUtil.getLoginIdAsLong();
        List<SysMenu> menus;
        if (isAdmin(userId)) {
            menus = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                    .eq(SysMenu::getStatus, 1)
                    .orderByAsc(SysMenu::getSort)
                    .orderByAsc(SysMenu::getId));
        } else {
            List<Long> roleIds = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                            .eq(SysUserRole::getUserId, userId))
                    .stream().map(SysUserRole::getRoleId).toList();
            if (roleIds.isEmpty()) {
                return Collections.emptyList();
            }
            List<Long> enabledRoleIds = roleMapper.selectBatchIds(roleIds).stream()
                    .filter(r -> Objects.equals(r.getStatus(), 1))
                    .map(SysRole::getId).toList();
            if (enabledRoleIds.isEmpty()) {
                return Collections.emptyList();
            }
            List<Long> menuIds = roleMenuMapper.selectList(new LambdaQueryWrapper<SysRoleMenu>()
                            .in(SysRoleMenu::getRoleId, enabledRoleIds))
                    .stream().map(SysRoleMenu::getMenuId).distinct().toList();
            if (menuIds.isEmpty()) {
                return Collections.emptyList();
            }
            menus = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                    .in(SysMenu::getId, menuIds)
                    .eq(SysMenu::getStatus, 1)
                    .orderByAsc(SysMenu::getSort)
                    .orderByAsc(SysMenu::getId));
        }

        // 路由只挂目录和菜单，按钮不进路由
        List<SysMenu> routeMenus = menus.stream()
                .filter(m -> MENU_TYPE_DIR.equals(m.getMenuType()) || MENU_TYPE_MENU.equals(m.getMenuType()))
                .toList();

        List<MenuRouteVO> nodes = routeMenus.stream().map(this::toRouteVO).toList();
        return buildRouteTree(nodes);
    }

    /**
     * 菜单详情。
     */
    public MenuVO detail(Long id) {
        SysMenu menu = menuMapper.selectById(id);
        if (menu == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "菜单不存在");
        }
        return toVO(menu);
    }

    // ==================== 写操作 ====================

    /**
     * 新增菜单。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(MenuSaveDTO dto) {
        validateMenuType(dto.getMenuType());
        validateParent(dto.getParentId());

        // 非按钮类型，同 parentId 下 menuName 唯一
        if (!MENU_TYPE_BUTTON.equals(dto.getMenuType())) {
            long dup = menuMapper.selectCount(new LambdaQueryWrapper<SysMenu>()
                    .eq(SysMenu::getParentId, dto.getParentId())
                    .eq(SysMenu::getMenuName, dto.getMenuName()));
            if (dup > 0) {
                throw new BusinessException(ResultCode.CONFLICT, "同层级下菜单名称已存在");
            }
        }

        SysMenu menu = new SysMenu();
        applyDto(menu, dto);
        menuMapper.insert(menu);
        return menu.getId();
    }

    /**
     * 修改菜单。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(MenuSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "菜单 ID 不能为空");
        }
        SysMenu existing = menuMapper.selectById(dto.getId());
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "菜单不存在");
        }
        validateMenuType(dto.getMenuType());

        // 不能把 parentId 改成自己本身
        if (Objects.equals(dto.getParentId(), dto.getId())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "父级菜单不能设为自身");
        }
        validateParent(dto.getParentId(), dto.getId());

        // 非按钮类型，同 parentId 下 menuName 唯一（排除自身）
        if (!MENU_TYPE_BUTTON.equals(dto.getMenuType())) {
            long dup = menuMapper.selectCount(new LambdaQueryWrapper<SysMenu>()
                    .eq(SysMenu::getParentId, dto.getParentId())
                    .eq(SysMenu::getMenuName, dto.getMenuName())
                    .ne(SysMenu::getId, dto.getId()));
            if (dup > 0) {
                throw new BusinessException(ResultCode.CONFLICT, "同层级下菜单名称已存在");
            }
        }

        SysMenu menu = new SysMenu();
        menu.setId(dto.getId());
        applyDto(menu, dto);
        menuMapper.updateById(menu);
    }

    /**
     * 启用 / 停用菜单。
     */
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, Integer status) {
        SysMenu existing = menuMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "菜单不存在");
        }
        if (!Objects.equals(status, 0) && !Objects.equals(status, 1)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态只能为 0 或 1");
        }
        SysMenu menu = new SysMenu();
        menu.setId(id);
        menu.setStatus(status);
        menuMapper.updateById(menu);
    }

    /**
     * 逻辑删除菜单，同时物理删除 role_menu 关联。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        SysMenu existing = menuMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "菜单不存在");
        }
        // 不能有子菜单
        long childCount = menuMapper.selectCount(new LambdaQueryWrapper<SysMenu>()
                .eq(SysMenu::getParentId, id));
        if (childCount > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "存在子菜单，无法删除");
        }
        // 物理删除角色菜单关联（关联表无 @TableLogic）
        roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>()
                .eq(SysRoleMenu::getMenuId, id));
        menuMapper.deleteById(id);
    }

    // ==================== 私有工具 ====================

    /**
     * 校验菜单类型必须是 M / C / F。
     */
    private void validateMenuType(String menuType) {
        if (!Arrays.asList(MENU_TYPE_DIR, MENU_TYPE_MENU, MENU_TYPE_BUTTON).contains(menuType)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "菜单类型只能为 M、C、F");
        }
    }

    /**
     * 校验父级菜单存在性（新增场景）。
     */
    private void validateParent(Long parentId) {
        if (Objects.equals(parentId, ROOT_PARENT_ID)) {
            return;
        }
        SysMenu parent = menuMapper.selectById(parentId);
        if (parent == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "父级菜单不存在");
        }
    }

    /**
     * 校验父级菜单存在性（修改场景，排除当前节点自身的祖先链简化：只校验存在性）。
     */
    private void validateParent(Long parentId, Long selfId) {
        if (Objects.equals(parentId, ROOT_PARENT_ID)) {
            return;
        }
        SysMenu parent = menuMapper.selectById(parentId);
        if (parent == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "父级菜单不存在");
        }
    }

    /**
     * 判断当前用户是否为超级管理员（角色 key = admin）。
     */
    private boolean isAdmin(Long userId) {
        List<Long> roleIds = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                        .eq(SysUserRole::getUserId, userId))
                .stream().map(SysUserRole::getRoleId).toList();
        if (roleIds.isEmpty()) {
            return false;
        }
        return roleMapper.selectBatchIds(roleIds).stream()
                .filter(r -> Objects.equals(r.getStatus(), 1))
                .map(SysRole::getRoleKey)
                .filter(StringUtils::hasText)
                .anyMatch(ROLE_ADMIN::equals);
    }

    /**
     * 将扁平菜单列表按 parentId 组装成树（MenuTreeVO）。
     */
    private List<MenuTreeVO> buildTree(List<MenuTreeVO> all) {
        if (all == null || all.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, MenuTreeVO> map = all.stream()
                .collect(Collectors.toMap(MenuTreeVO::getId, v -> v));
        List<MenuTreeVO> roots = new ArrayList<>();
        for (MenuTreeVO node : all) {
            if (Objects.equals(node.getParentId(), ROOT_PARENT_ID)) {
                roots.add(node);
            } else {
                MenuTreeVO parent = map.get(node.getParentId());
                if (parent != null) {
                    parent.getChildren().add(node);
                } else {
                    // 父节点不在本次查询结果中，降级挂到根
                    roots.add(node);
                }
            }
        }
        return roots;
    }

    /**
     * 将扁平菜单路由节点按 parentId 组装成树（MenuRouteVO）。
     */
    private List<MenuRouteVO> buildRouteTree(List<MenuRouteVO> all) {
        if (all == null || all.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, MenuRouteVO> map = all.stream()
                .collect(Collectors.toMap(MenuRouteVO::getId, v -> v));
        List<MenuRouteVO> roots = new ArrayList<>();
        for (MenuRouteVO node : all) {
            if (Objects.equals(node.getParentId(), ROOT_PARENT_ID)) {
                roots.add(node);
            } else {
                MenuRouteVO parent = map.get(node.getParentId());
                if (parent != null) {
                    parent.getChildren().add(node);
                } else {
                    roots.add(node);
                }
            }
        }
        return roots;
    }

    /**
     * DTO 字段拷贝到实体（不含 id）。
     */
    private void applyDto(SysMenu menu, MenuSaveDTO dto) {
        menu.setParentId(dto.getParentId());
        menu.setMenuName(dto.getMenuName());
        menu.setMenuType(dto.getMenuType());
        menu.setPath(dto.getPath());
        menu.setComponent(dto.getComponent());
        menu.setPerms(dto.getPerms());
        menu.setIcon(dto.getIcon());
        menu.setSort(dto.getSort());
        menu.setVisible(dto.getVisible());
        menu.setStatus(dto.getStatus());
    }

    // ==================== VO 转换 ====================

    private MenuVO toVO(SysMenu e) {
        MenuVO vo = new MenuVO();
        vo.setId(e.getId());
        vo.setParentId(e.getParentId());
        vo.setMenuName(e.getMenuName());
        vo.setMenuType(e.getMenuType());
        vo.setPath(e.getPath());
        vo.setComponent(e.getComponent());
        vo.setPerms(e.getPerms());
        vo.setIcon(e.getIcon());
        vo.setSort(e.getSort());
        vo.setVisible(e.getVisible());
        vo.setStatus(e.getStatus());
        vo.setCreateTime(e.getCreateTime());
        vo.setUpdateTime(e.getUpdateTime());
        return vo;
    }

    private MenuTreeVO toTreeVO(SysMenu e) {
        MenuTreeVO vo = new MenuTreeVO();
        vo.setId(e.getId());
        vo.setParentId(e.getParentId());
        vo.setMenuName(e.getMenuName());
        vo.setMenuType(e.getMenuType());
        vo.setPath(e.getPath());
        vo.setComponent(e.getComponent());
        vo.setPerms(e.getPerms());
        vo.setIcon(e.getIcon());
        vo.setSort(e.getSort());
        vo.setVisible(e.getVisible());
        vo.setStatus(e.getStatus());
        vo.setCreateTime(e.getCreateTime());
        vo.setUpdateTime(e.getUpdateTime());
        return vo;
    }

    private MenuRouteVO toRouteVO(SysMenu e) {
        MenuRouteVO vo = new MenuRouteVO();
        vo.setId(e.getId());
        vo.setParentId(e.getParentId());
        vo.setName(e.getMenuName());
        vo.setPath(e.getPath());
        vo.setComponent(MENU_TYPE_DIR.equals(e.getMenuType()) ? LAYOUT : e.getComponent());
        vo.setRedirect(null);

        RouteMeta meta = new RouteMeta();
        meta.setTitle(e.getMenuName());
        meta.setIcon(e.getIcon());
        meta.setHidden(Objects.equals(e.getVisible(), 0));
        meta.setPermission(e.getPerms());
        vo.setMeta(meta);
        return vo;
    }
}
