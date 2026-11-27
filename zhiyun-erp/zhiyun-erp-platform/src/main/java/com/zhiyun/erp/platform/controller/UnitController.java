package com.zhiyun.erp.platform.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.platform.dto.UnitQuery;
import com.zhiyun.erp.platform.dto.UnitSaveDTO;
import com.zhiyun.erp.platform.service.UnitService;
import com.zhiyun.erp.platform.vo.UnitVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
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
 * 计量单位接口：启用的单位下拉 + 管理页分页与增删改。
 */
@RestController
@RequestMapping("/api/platform/unit")
@RequiredArgsConstructor
@Validated
public class UnitController {

    private final UnitService unitService;

    /**
     * 启用单位列表（物料表单下拉用）。
     */
    @GetMapping("/list")
    public Result<List<UnitVO>> list() {
        return Result.ok(unitService.listEnabled());
    }

    /**
     * 单位分页查询。
     */
    @GetMapping("/page")
    public Result<PageResult<UnitVO>> page(@Valid UnitQuery query) {
        return Result.ok(unitService.page(query));
    }

    /**
     * 新增单位，返回主键。
     */
    @SaCheckPermission("md:unit:add")
    @PostMapping
    public Result<Long> save(@Valid @RequestBody UnitSaveDTO dto) {
        return Result.ok(unitService.save(dto));
    }

    /**
     * 修改单位。
     */
    @SaCheckPermission("md:unit:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody UnitSaveDTO dto) {
        unitService.update(dto);
        return Result.ok();
    }

    /**
     * 删除单位：已被物料引用时会被拒绝。
     */
    @SaCheckPermission("md:unit:delete")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        unitService.delete(id);
        return Result.ok();
    }

    /**
     * 启用 / 停用单位。
     */
    @SaCheckPermission("md:unit:edit")
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable("id") Long id, @RequestParam("status") Integer status) {
        unitService.changeStatus(id, status);
        return Result.ok();
    }
}
