package com.zhiyun.erp.production.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.production.dto.IssueQuery;
import com.zhiyun.erp.production.dto.IssueSaveDTO;
import com.zhiyun.erp.production.service.PrdMaterialIssueService;
import com.zhiyun.erp.production.vo.IssueVO;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * 生产领料单接口。
 * 路径前缀 /api/production/material-issue，与网关路由 /api/production/** → erp-production 对应。
 */
@RestController
@RequestMapping("/api/production/material-issue")
@RequiredArgsConstructor
@Validated
public class PrdMaterialIssueController {

    private final PrdMaterialIssueService prdMaterialIssueService;

    /**
     * 分页查询领料单列表。
     */
    @GetMapping("/page")
    public Result<PageResult<IssueVO>> page(@Valid IssueQuery query) {
        return Result.ok(prdMaterialIssueService.page(query));
    }

    /**
     * 查询领料单详情（含领料明细）。
     */
    @GetMapping("/{id}")
    public Result<IssueVO> detail(@PathVariable("id") Long id) {
        return Result.ok(prdMaterialIssueService.getDetail(id));
    }

    /**
     * 新增领料单（草稿）。
     */
    @SaCheckPermission("prd:issue:add")
    @PostMapping
    public Result<Long> save(@Valid @RequestBody IssueSaveDTO dto) {
        return Result.ok(prdMaterialIssueService.save(dto));
    }

    /**
     * 修改领料单：仅草稿可改，明细全量替换。
     */
    @SaCheckPermission("prd:issue:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody IssueSaveDTO dto) {
        prdMaterialIssueService.update(dto);
        return Result.ok();
    }

    /**
     * 审核领料：0 草稿 → 1 已领料，扣减库存并推进工单。
     */
    @SaCheckPermission("prd:issue:audit")
    @PutMapping("/{id}/audit")
    public Result<Void> audit(@PathVariable("id") Long id) {
        prdMaterialIssueService.audit(id);
        return Result.ok();
    }

    /**
     * 删除领料单：仅草稿可删。
     */
    @SaCheckPermission("prd:issue:delete")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        prdMaterialIssueService.delete(id);
        return Result.ok();
    }
}
