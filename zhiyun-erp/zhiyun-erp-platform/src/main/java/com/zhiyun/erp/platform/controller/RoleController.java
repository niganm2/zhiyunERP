package com.zhiyun.erp.platform.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.platform.dto.RoleQuery;
import com.zhiyun.erp.platform.dto.RoleSaveDTO;
import com.zhiyun.erp.platform.service.RoleService;
import com.zhiyun.erp.platform.vo.RoleDetailVO;
import com.zhiyun.erp.platform.vo.RoleOptionVO;
import com.zhiyun.erp.platform.vo.RoleVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 角色接口：角色 CRUD + 启用角色下拉 + 角色菜单分配。
 */
@RestController
@RequestMapping("/api/platform/role")
@RequiredArgsConstructor
public class RoleController {

    private final RoleService roleService;

    /**
     * 分页查询角色。
     */
    @GetMapping("/page")
    public Result<PageResult<RoleVO>> page(@Valid RoleQuery query) {
        return Result.ok(roleService.page(query));
    }

    /**
     * 启用角色下拉：用户分配角色时使用。
     */
    @GetMapping("/options")
    public Result<List<RoleOptionVO>> options() {
        return Result.ok(roleService.listEnabled());
    }

    /**
     * 角色详情（含已分配菜单）。
     */
    @GetMapping("/{id}")
    public Result<RoleDetailVO> detail(@PathVariable("id") Long id) {
        return Result.ok(roleService.detail(id));
    }

    /**
     * 新增角色。
     */
    @SaCheckPermission("system:role:add")
    @PostMapping
    public Result<Long> create(@Valid @RequestBody RoleSaveDTO dto) {
        return Result.ok(roleService.save(dto));
    }

    /**
     * 修改角色。
     */
    @SaCheckPermission("system:role:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody RoleSaveDTO dto) {
        roleService.update(dto);
        return Result.ok();
    }

    /**
     * 启用 / 停用角色。status=1 启用，status=0 停用。
     */
    @SaCheckPermission("system:role:edit")
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable("id") Long id, @RequestParam("status") Integer status) {
        roleService.changeStatus(id, status);
        return Result.ok();
    }

    /**
     * 分配菜单权限。
     */
    @SaCheckPermission("system:role:edit")
    @PutMapping("/{id}/menus")
    public Result<Void> changeMenus(@PathVariable("id") Long id, @RequestBody List<Long> menuIds) {
        roleService.changeMenus(id, menuIds);
        return Result.ok();
    }

    /**
     * 删除角色。
     */
    @SaCheckPermission("system:role:delete")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        roleService.delete(id);
        return Result.ok();
    }
}
