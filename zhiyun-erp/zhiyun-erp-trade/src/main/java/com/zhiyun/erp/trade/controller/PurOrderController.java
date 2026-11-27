package com.zhiyun.erp.trade.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.trade.dto.PurOrderQuery;
import com.zhiyun.erp.trade.dto.PurOrderSaveDTO;
import com.zhiyun.erp.trade.service.PurOrderService;
import com.zhiyun.erp.trade.vo.PurOrderVO;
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
 * 采购订单接口。
 * 路径统一以 /api/trade/purchase/order 开头，网关按 /api/trade/** 路由到本服务。
 * 所有 @PathVariable 显式写参数名：父 POM 虽已开启 -parameters，显式命名更稳妥。
 */
@RestController
@RequestMapping("/api/trade/purchase/order")
@RequiredArgsConstructor
@Validated
public class PurOrderController {

    private final PurOrderService purOrderService;

    /**
     * 分页查询采购订单。
     */
    @GetMapping("/page")
    public Result<PageResult<PurOrderVO>> page(@Valid PurOrderQuery query) {
        return Result.ok(purOrderService.page(query));
    }

    /**
     * 查询采购订单详情，含明细行。
     */
    @GetMapping("/{id}")
    public Result<PurOrderVO> detail(@PathVariable("id") Long id) {
        return Result.ok(purOrderService.getDetail(id));
    }

    /**
     * 新增采购订单，返回主键。
     */
    @SaCheckPermission("trade:po:add")
    @PostMapping
    public Result<Long> save(@Valid @RequestBody PurOrderSaveDTO dto) {
        return Result.ok(purOrderService.save(dto));
    }

    /**
     * 修改采购订单：只有草稿可改，明细全量替换。
     */
    @SaCheckPermission("trade:po:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody PurOrderSaveDTO dto) {
        purOrderService.update(dto);
        return Result.ok();
    }

    /**
     * 审核采购订单：草稿 → 已审核，审核后明细锁定。
     */
    @SaCheckPermission("trade:po:audit")
    @PutMapping("/{id}/audit")
    public Result<Void> audit(@PathVariable("id") Long id) {
        purOrderService.audit(id);
        return Result.ok();
    }

    /**
     * 关闭采购订单：已审核 / 部分入库 → 已关闭。
     */
    @SaCheckPermission("trade:po:close")
    @PutMapping("/{id}/close")
    public Result<Void> close(@PathVariable("id") Long id) {
        purOrderService.close(id);
        return Result.ok();
    }

    /**
     * 删除采购订单：只有草稿可删，主表逻辑删除 + 明细物理删除。
     */
    @SaCheckPermission("trade:po:delete")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        purOrderService.delete(id);
        return Result.ok();
    }
}
