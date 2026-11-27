package com.zhiyun.erp.trade.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.trade.dto.PurInboundQuery;
import com.zhiyun.erp.trade.dto.PurInboundSaveDTO;
import com.zhiyun.erp.trade.service.PurInboundService;
import com.zhiyun.erp.trade.vo.PurInboundVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;

/**
 * 采购入库单接口。
 * 路径统一以 /api/trade/purchase/inbound 开头，网关按 /api/trade/** 路由到本服务。
 * 所有 @PathVariable 显式写参数名：父 POM 虽已开启 -parameters，显式命名更稳妥。
 */
@RestController
@RequestMapping("/api/trade/purchase/inbound")
@RequiredArgsConstructor
@Validated
public class PurInboundController {

    private final PurInboundService purInboundService;

    /**
     * 分页查询采购入库单。
     */
    @GetMapping("/page")
    public Result<PageResult<PurInboundVO>> page(@Valid PurInboundQuery query) {
        return Result.ok(purInboundService.page(query));
    }

    /**
     * 查询入库单详情，含明细行。
     */
    @GetMapping("/{id}")
    public Result<PurInboundVO> detail(@PathVariable("id") Long id) {
        return Result.ok(purInboundService.getDetail(id));
    }

    /**
     * 选单生成入库单草稿：从已审核采购订单带入剩余可入库明细，返回入库单主键。
     */
    @SaCheckPermission("trade:in:add")
    @PostMapping("/from-order/{orderId}")
    public Result<Long> createFromOrder(
            @PathVariable("orderId") Long orderId,
            @RequestParam("warehouseId") Long warehouseId,
            @RequestParam(value = "inboundDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inboundDate) {
        return Result.ok(purInboundService.createFromOrder(orderId, warehouseId, inboundDate));
    }

    /**
     * 新增入库单草稿，返回主键。
     */
    @SaCheckPermission("trade:in:add")
    @PostMapping
    public Result<Long> save(@Valid @RequestBody PurInboundSaveDTO dto) {
        return Result.ok(purInboundService.save(dto));
    }

    /**
     * 修改入库单：只有草稿可改，明细全量替换。
     */
    @SaCheckPermission("trade:in:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody PurInboundSaveDTO dto) {
        purInboundService.update(dto);
        return Result.ok();
    }

    /**
     * 审核入库：回写采购订单已入库数量 + 推进订单状态 + 调库存服务过账。
     */
    @SaCheckPermission("trade:in:audit")
    @PutMapping("/{id}/audit")
    public Result<Void> audit(@PathVariable("id") Long id) {
        purInboundService.audit(id);
        return Result.ok();
    }

    /**
     * 删除入库单：只有草稿可删，主表逻辑删除 + 明细物理删除。
     */
    @SaCheckPermission("trade:in:delete")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        purInboundService.delete(id);
        return Result.ok();
    }
}
