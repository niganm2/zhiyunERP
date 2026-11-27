package com.zhiyun.erp.platform.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.platform.dto.CategorySaveDTO;
import com.zhiyun.erp.platform.service.CategoryService;
import com.zhiyun.erp.platform.vo.CategoryNodeVO;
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
 * 物料分类管理接口。
 * 路径独立于物料：/api/platform/category，避免与 /material/{id} 这类动态路径产生匹配歧义。
 */
@RestController
@RequestMapping("/api/platform/category")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    /**
     * 分类树。
     */
    @GetMapping("/tree")
    public Result<List<CategoryNodeVO>> tree() {
        return Result.ok(categoryService.tree(false));
    }

    /**
     * 新增分类，返回主键。
     */
    @SaCheckPermission("md:category:add")
    @PostMapping
    public Result<Long> save(@Valid @RequestBody CategorySaveDTO dto) {
        return Result.ok(categoryService.save(dto));
    }

    /**
     * 修改分类。
     */
    @SaCheckPermission("md:category:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody CategorySaveDTO dto) {
        categoryService.update(dto);
        return Result.ok();
    }

    /**
     * 删除分类：有下级或被物料引用时会被拒绝。
     */
    @SaCheckPermission("md:category:delete")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        categoryService.delete(id);
        return Result.ok();
    }

    /**
     * 启用 / 停用分类。
     */
    @SaCheckPermission("md:category:edit")
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable("id") Long id, @RequestParam("status") Integer status) {
        categoryService.changeStatus(id, status);
        return Result.ok();
    }
}
