package com.zhiyun.erp.trade.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.trade.dto.SalOutboundQuery;
import com.zhiyun.erp.trade.dto.SalOutboundSaveDTO;
import com.zhiyun.erp.trade.service.SalOutboundService;
import com.zhiyun.erp.trade.vo.SalOutboundVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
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

/**
 * 销售出库单接口。
 * 路径统一以 /api/trade/sales/outbound 开头，网关按 /api/trade/** 路由到本服务。
 */
@RestController
@RequestMapping("/api/trade/sales/outbound")
@RequiredArgsConstructor
@Validated
public class SalOutboundController {

    private final SalOutboundService salOutboundService;

    /**
     * 分页查询出库单。
     */
    @GetMapping("/page")
    public Result<PageResult<SalOutboundVO>> page(@Valid SalOutboundQuery query) {
        return Result.ok(salOutboundService.page(query));
    }

    /**
     * 出库单详情，含明细行。
     */
    @GetMapping("/{id}")
    public Result<SalOutboundVO> detail(@PathVariable("id") Long id) {
        return Result.ok(salOutboundService.getDetail(id));
    }

    /**
     * 选单生成出库草稿：从已审核销售订单带出剩余可出库明细。
     */
    @SaCheckPermission("trade:out:add")
    @PostMapping("/from-order/{orderId}")
    public Result<Long> createFromOrder(@PathVariable("orderId") Long orderId,
                                        @RequestParam("warehouseId") @NotNull(message = "发货仓库不能为空") Long warehouseId) {
        return Result.ok(salOutboundService.createFromOrder(orderId, warehouseId));
    }

    /**
     * 新增出库草稿，返回主键。
     */
    @SaCheckPermission("trade:out:add")
    @PostMapping
    public Result<Long> save(@Valid @RequestBody SalOutboundSaveDTO dto) {
        return Result.ok(salOutboundService.save(dto));
    }

    /**
     * 修改出库草稿：只有草稿可改，明细全量替换。
     */
    @SaCheckPermission("trade:out:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody SalOutboundSaveDTO dto) {
        salOutboundService.update(dto);
        return Result.ok();
    }

    /**
     * 审核出库：回写订单已出库数量、推进订单状态、扣减库存写台账、回写成本。
     */
    @SaCheckPermission("trade:out:audit")
    @PutMapping("/{id}/audit")
    public Result<Void> audit(@PathVariable("id") Long id) {
        salOutboundService.audit(id);
        return Result.ok();
    }

    /**
     * 删除出库单：只有草稿可删。
     */
    @SaCheckPermission("trade:out:delete")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        salOutboundService.delete(id);
        return Result.ok();
    }
}
