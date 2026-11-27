package com.zhiyun.erp.platform.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.platform.dto.DeptSaveDTO;
import com.zhiyun.erp.platform.service.DeptService;
import com.zhiyun.erp.platform.vo.DeptTreeVO;
import com.zhiyun.erp.platform.vo.DeptVO;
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
 * 部门接口：部门树管理、启用部门下拉。
 * <p>TODO: 权限注解 system:dept:* 待细化后补充。
 */
@RestController
@RequestMapping("/api/platform/dept")
@RequiredArgsConstructor
public class DeptController {

    private final DeptService deptService;

    /**
     * 全量部门树（含停用），管理页使用。
     */
    @GetMapping("/tree")
    public Result<List<DeptTreeVO>> tree() {
        return Result.ok(deptService.tree());
    }

    /**
     * 启用部门下拉选项。
     */
    @GetMapping("/options")
    public Result<List<DeptTreeVO>> options() {
        return Result.ok(deptService.listEnabled());
    }

    /**
     * 新增部门。
     */
    @SaCheckPermission("system:dept:add")
    @PostMapping
    public Result<Long> create(@Valid @RequestBody DeptSaveDTO dto) {
        return Result.ok(deptService.save(dto));
    }

    /**
     * 修改部门。
     */
    @SaCheckPermission("system:dept:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody DeptSaveDTO dto) {
        deptService.update(dto);
        return Result.ok();
    }

    /**
     * 启用 / 停用部门。
     */
    @SaCheckPermission("system:dept:edit")
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable("id") Long id,
                                     @RequestParam("status") Integer status) {
        deptService.changeStatus(id, status);
        return Result.ok();
    }

    /**
     * 删除部门。
     */
    @SaCheckPermission("system:dept:delete")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        deptService.delete(id);
        return Result.ok();
    }
}
