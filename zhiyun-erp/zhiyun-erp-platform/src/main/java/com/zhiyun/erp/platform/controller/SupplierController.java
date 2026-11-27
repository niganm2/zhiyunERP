package com.zhiyun.erp.platform.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.api.dto.SupplierDTO;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.platform.dto.SupplierQuery;
import com.zhiyun.erp.platform.dto.SupplierSaveDTO;
import com.zhiyun.erp.platform.service.SupplierService;
import com.zhiyun.erp.platform.vo.SupplierVO;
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
 * 供应商接口：供应商档案维护 + 启用供应商下拉。
 */
@RestController
@RequestMapping("/api/platform/supplier")
@RequiredArgsConstructor
public class SupplierController {

    private final SupplierService supplierService;

    /**
     * 分页查询供应商。
     * GET /api/platform/supplier/page?keyword=&status=&pageNo=1&pageSize=10
     */
    @GetMapping("/page")
    public Result<PageResult<SupplierVO>> page(@Valid SupplierQuery query) {
        return Result.ok(supplierService.page(query));
    }

    /**
     * 启用供应商列表：采购订单选择供应商时使用。
     */
    @GetMapping("/options")
    public Result<List<SupplierDTO>> options() {
        return Result.ok(supplierService.listEnabled());
    }

    /**
     * 新增供应商，返回新生成的雪花 ID（序列化为字符串）。
     */
    @SaCheckPermission("md:supplier:add")
    @PostMapping
    public Result<Long> create(@Valid @RequestBody SupplierSaveDTO dto) {
        return Result.ok(supplierService.save(dto));
    }

    /**
     * 修改供应商。DTO 中必须带 id。
     */
    @SaCheckPermission("md:supplier:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody SupplierSaveDTO dto) {
        supplierService.update(dto);
        return Result.ok();
    }

    /**
     * 启用 / 停用。status=1 启用，status=0 停用。
     */
    @SaCheckPermission("md:supplier:edit")
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable("id") Long id,
                                     @RequestParam("status") Integer status) {
        supplierService.changeStatus(id, status);
        return Result.ok();
    }

    /**
     * 删除供应商（逻辑删除）。存在价格记录时禁止删除。
     */
    @SaCheckPermission("md:supplier:delete")
    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable("id") Long id) {
        supplierService.delete(id);
        return Result.ok();
    }
}
