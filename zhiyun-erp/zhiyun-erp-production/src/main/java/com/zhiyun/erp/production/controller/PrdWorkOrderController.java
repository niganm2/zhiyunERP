package com.zhiyun.erp.production.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.production.dto.WorkOrderQuery;
import com.zhiyun.erp.production.dto.WorkOrderSaveDTO;
import com.zhiyun.erp.production.service.PrdWorkOrderService;
import com.zhiyun.erp.production.vo.WorkOrderVO;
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
 * 生产工单接口。
 * 路径前缀 /api/production/work-order，与网关路由 /api/production/** → erp-production 对应。
 */
@RestController
@RequestMapping("/api/production/work-order")
@RequiredArgsConstructor
@Validated
public class PrdWorkOrderController {

    private final PrdWorkOrderService prdWorkOrderService;

    /**
     * 分页查询工单列表。
     */
    @GetMapping("/page")
    public Result<PageResult<WorkOrderVO>> page(@Valid WorkOrderQuery query) {
        return Result.ok(prdWorkOrderService.page(query));
    }

    /**
     * 查询工单详情（含用料明细）。
     */
    @GetMapping("/{id}")
    public Result<WorkOrderVO> detail(@PathVariable("id") Long id) {
        return Result.ok(prdWorkOrderService.getDetail(id));
    }

    /**
     * 新增工单（草稿）。
     */
    @SaCheckPermission("prd:wo:add")
    @PostMapping
    public Result<Long> save(@Valid @RequestBody WorkOrderSaveDTO dto) {
        return Result.ok(prdWorkOrderService.save(dto));
    }

    /**
     * 修改工单：仅草稿可改，明细全量替换。
     */
    @SaCheckPermission("prd:wo:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody WorkOrderSaveDTO dto) {
        prdWorkOrderService.update(dto);
        return Result.ok();
    }

    /**
     * 下达工单：0 草稿 → 1 已下达。
     */
    @SaCheckPermission("prd:wo:release")
    @PutMapping("/{id}/release")
    public Result<Void> release(@PathVariable("id") Long id) {
        prdWorkOrderService.release(id);
        return Result.ok();
    }

    /**
     * 关闭工单：1 已下达 / 2 生产中 → 4 已关闭。
     */
    @SaCheckPermission("prd:wo:close")
    @PutMapping("/{id}/close")
    public Result<Void> close(@PathVariable("id") Long id) {
        prdWorkOrderService.close(id);
        return Result.ok();
    }

    /**
     * 删除工单：仅草稿可删，主表逻辑删除、明细物理删除。
     */
    @SaCheckPermission("prd:wo:delete")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        prdWorkOrderService.delete(id);
        return Result.ok();
    }
}
