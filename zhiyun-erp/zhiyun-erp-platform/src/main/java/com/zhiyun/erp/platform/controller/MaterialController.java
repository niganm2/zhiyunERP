package com.zhiyun.erp.platform.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.platform.dto.MaterialQuery;
import com.zhiyun.erp.platform.dto.MaterialSaveDTO;
import com.zhiyun.erp.platform.service.MaterialService;
import com.zhiyun.erp.platform.vo.CategoryNodeVO;
import com.zhiyun.erp.platform.vo.MaterialOptionVO;
import com.zhiyun.erp.platform.vo.MaterialVO;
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
 * 物料档案接口。
 * 路由前缀 /api/platform/** 由网关转发到本服务，因此 Controller 内路径包含 /api/platform。
 */
@RestController
@RequestMapping("/api/platform/material")
@RequiredArgsConstructor
public class MaterialController {

    private final MaterialService materialService;

    /**
     * 分页查询物料。
     * GET /api/platform/material/page?keyword=M&categoryId=&materialType=&status=&pageNo=1&pageSize=10
     */
    @GetMapping("/page")
    public Result<PageResult<MaterialVO>> page(@Valid MaterialQuery query) {
        return Result.ok(materialService.page(query));
    }

    /**
     * 物料详情。
     * 注意：/options 与 /category/tree 是字面量路径，Spring 会优先匹配它们，
     * 不会被下面的 /{id} 抢占。
     */
    @GetMapping("/{id}")
    public Result<MaterialVO> detail(@PathVariable("id") Long id) {
        return Result.ok(materialService.getDetail(id));
    }

    /**
     * 物料下拉选项：只返回启用物料，供 BOM 选料与单据选料使用。
     */
    @GetMapping("/options")
    public Result<List<MaterialOptionVO>> options() {
        return Result.ok(materialService.listOptions());
    }

    /**
     * 物料分类树。
     */
    @GetMapping("/category/tree")
    public Result<List<CategoryNodeVO>> categoryTree() {
        return Result.ok(materialService.categoryTree());
    }

    /**
     * 新增物料，返回新生成的雪花 ID（序列化为字符串）。
     */
    @SaCheckPermission("md:material:add")
    @PostMapping
    public Result<Long> create(@Valid @RequestBody MaterialSaveDTO dto) {
        return Result.ok(materialService.save(dto));
    }

    /**
     * 修改物料。DTO 中必须带 id 与 version（乐观锁）。
     */
    @SaCheckPermission("md:material:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody MaterialSaveDTO dto) {
        materialService.update(dto);
        return Result.ok();
    }

    /**
     * 启用 / 停用。status=1 启用，status=0 停用。
     */
    @SaCheckPermission("md:material:edit")
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable("id") Long id,
                                     @RequestParam("status") Integer status) {
        materialService.changeStatus(id, status);
        return Result.ok();
    }

    /**
     * 删除物料（逻辑删除）。
     */
    @SaCheckPermission("md:material:delete")
    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable("id") Long id) {
        materialService.delete(id);
        return Result.ok();
    }
}
