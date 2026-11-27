package com.zhiyun.erp.platform.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.platform.dto.MenuSaveDTO;
import com.zhiyun.erp.platform.service.MenuService;
import com.zhiyun.erp.platform.vo.MenuRouteVO;
import com.zhiyun.erp.platform.vo.MenuTreeVO;
import com.zhiyun.erp.platform.vo.MenuVO;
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
 * 菜单接口：菜单树（管理页 / 用户路由）+ 菜单 CRUD。
 */
@RestController
@RequestMapping("/api/platform/menu")
@RequiredArgsConstructor
public class MenuController {

    private final MenuService menuService;

    /**
     * 菜单树（全量带停用状态）：菜单管理页使用。
     */
    @GetMapping("/tree")
    public Result<List<MenuTreeVO>> tree() {
        return Result.ok(menuService.tree());
    }

    /**
     * 当前登录用户的路由：前端动态菜单渲染。
     * 必须带 token（Sa-Token 拦截器校验登录）。
     */
    @GetMapping("/routes")
    public Result<List<MenuRouteVO>> routes() {
        return Result.ok(menuService.routes());
    }

    /**
     * 菜单详情。
     */
    @GetMapping("/{id}")
    public Result<MenuVO> detail(@PathVariable("id") Long id) {
        return Result.ok(menuService.detail(id));
    }

    /**
     * 新增菜单。
     */
    @SaCheckPermission("system:menu:add")
    @PostMapping
    public Result<Long> create(@Valid @RequestBody MenuSaveDTO dto) {
        return Result.ok(menuService.save(dto));
    }

    /**
     * 修改菜单。
     */
    @SaCheckPermission("system:menu:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody MenuSaveDTO dto) {
        menuService.update(dto);
        return Result.ok();
    }

    /**
     * 启用 / 停用菜单。status=1 启用，status=0 停用。
     */
    @SaCheckPermission("system:menu:edit")
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable("id") Long id, @RequestParam("status") Integer status) {
        menuService.changeStatus(id, status);
        return Result.ok();
    }

    /**
     * 删除菜单。
     */
    @SaCheckPermission("system:menu:delete")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        menuService.delete(id);
        return Result.ok();
    }
}
