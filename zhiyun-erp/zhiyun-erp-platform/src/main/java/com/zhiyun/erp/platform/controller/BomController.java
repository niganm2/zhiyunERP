package com.zhiyun.erp.platform.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.api.dto.BomOptionDTO;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.platform.dto.BomQuery;
import com.zhiyun.erp.platform.dto.BomSaveDTO;
import com.zhiyun.erp.platform.service.BomService;
import com.zhiyun.erp.platform.vo.BomVO;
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
 * BOM 管理接口。
 * 类上 @Validated 让查询对象的字段校验（页码、每页条数）也能生效。
 */
@RestController
@RequestMapping("/api/platform/bom")
@RequiredArgsConstructor
@Validated
public class BomController {

    private final BomService bomService;

    /**
     * 分页查询 BOM。
     */
    @GetMapping("/page")
    public Result<PageResult<BomVO>> page(@Valid BomQuery query) {
        return Result.ok(bomService.page(query));
    }

    /**
     * 启用 BOM 选项：供生产服务 MRP 运算使用，含子件明细。
     */
    @GetMapping("/options")
    public Result<List<BomOptionDTO>> options() {
        return Result.ok(bomService.listOptions());
    }

    /**
     * BOM 详情：头部 + 明细行。
     */
    @GetMapping("/{id}")
    public Result<BomVO> detail(@PathVariable("id") Long id) {
        return Result.ok(bomService.getDetail(id));
    }

    /**
     * 新增 BOM，返回新主键。
     */
    @SaCheckPermission("md:bom:add")
    @PostMapping
    public Result<Long> save(@Valid @RequestBody BomSaveDTO dto) {
        return Result.ok(bomService.save(dto));
    }

    /**
     * 修改 BOM（明细全量替换）。
     */
    @SaCheckPermission("md:bom:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody BomSaveDTO dto) {
        bomService.update(dto);
        return Result.ok();
    }

    /**
     * 删除 BOM：主表逻辑删除，明细物理删除。
     */
    @SaCheckPermission("md:bom:delete")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        bomService.delete(id);
        return Result.ok();
    }

    /**
     * 启用 / 停用 BOM。
     */
    @SaCheckPermission("md:bom:edit")
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable("id") Long id, @RequestParam("status") Integer status) {
        bomService.changeStatus(id, status);
        return Result.ok();
    }
}
