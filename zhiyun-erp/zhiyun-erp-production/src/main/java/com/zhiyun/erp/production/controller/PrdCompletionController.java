package com.zhiyun.erp.production.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.production.dto.CompletionQuery;
import com.zhiyun.erp.production.dto.CompletionSaveDTO;
import com.zhiyun.erp.production.service.PrdCompletionService;
import com.zhiyun.erp.production.vo.CompletionVO;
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
 * 生产完工入库接口。
 * 路径前缀 /api/production/completion，与网关路由 /api/production/** → erp-production 对应。
 */
@RestController
@RequestMapping("/api/production/completion")
@RequiredArgsConstructor
@Validated
public class PrdCompletionController {

    private final PrdCompletionService prdCompletionService;

    /**
     * 分页查询完工单列表。
     */
    @GetMapping("/page")
    public Result<PageResult<CompletionVO>> page(@Valid CompletionQuery query) {
        return Result.ok(prdCompletionService.page(query));
    }

    /**
     * 查询完工单详情。
     */
    @GetMapping("/{id}")
    public Result<CompletionVO> detail(@PathVariable("id") Long id) {
        return Result.ok(prdCompletionService.getDetail(id));
    }

    /**
     * 新增完工单（草稿）。
     */
    @SaCheckPermission("prd:comp:add")
    @PostMapping
    public Result<Long> save(@Valid @RequestBody CompletionSaveDTO dto) {
        return Result.ok(prdCompletionService.save(dto));
    }

    /**
     * 修改完工单：仅草稿可改。
     */
    @SaCheckPermission("prd:comp:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody CompletionSaveDTO dto) {
        prdCompletionService.update(dto);
        return Result.ok();
    }

    /**
     * 审核完工入库：0 草稿 → 1 已入库，增加成品库存并回写工单。
     */
    @SaCheckPermission("prd:comp:audit")
    @PutMapping("/{id}/audit")
    public Result<Void> audit(@PathVariable("id") Long id) {
        prdCompletionService.audit(id);
        return Result.ok();
    }

    /**
     * 删除完工单：仅草稿可删。
     */
    @SaCheckPermission("prd:comp:delete")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        prdCompletionService.delete(id);
        return Result.ok();
    }
}
