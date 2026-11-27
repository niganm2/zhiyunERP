package com.zhiyun.erp.inventory.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.api.dto.StockInboundRequest;
import com.zhiyun.erp.api.dto.StockOutboundCostDTO;
import com.zhiyun.erp.api.dto.StockOutboundRequest;
import com.zhiyun.erp.api.dto.StockReleaseRequest;
import com.zhiyun.erp.api.dto.StockReserveRequest;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.inventory.service.ReservationService;
import com.zhiyun.erp.inventory.service.StockService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 库存接口：出入库过账入口，供 trade 服务通过 Feign 调用。
 */
@RestController
@RequestMapping("/api/inventory/stock")
@RequiredArgsConstructor
public class StockController {

    private final StockService stockService;
    private final ReservationService reservationService;

    /**
     * 入库过账：采购入库单审核通过后调用，同单据重复调用会被幂等拦截。
     */
    @SaCheckPermission("inv:stock:inbound")
    @PostMapping("/inbound")
    public Result<Void> inbound(@RequestBody StockInboundRequest request) {
        stockService.inbound(request);
        return Result.ok();
    }

    /**
     * 出库过账：销售出库单审核通过后调用。
     * 返回每行出库成本（移动加权均价），供 trade 回写出库单成本字段。
     */
    @SaCheckPermission("inv:stock:outbound")
    @PostMapping("/outbound")
    public Result<List<StockOutboundCostDTO>> outbound(@RequestBody StockOutboundRequest request) {
        return Result.ok(stockService.outbound(request));
    }

    /**
     * 库存预占：销售订单审核时调用，锁定仓库级可用量防止超卖。
     */
    @SaCheckPermission("inv:stock:reserve")
    @PostMapping("/reserve")
    public Result<Void> reserve(@RequestBody StockReserveRequest request) {
        reservationService.reserve(request);
        return Result.ok();
    }

    /**
     * 预占释放：销售订单关闭时调用，整单释放剩余锁定量。
     */
    @SaCheckPermission("inv:stock:release")
    @PostMapping("/release")
    public Result<Void> release(@RequestBody StockReleaseRequest request) {
        reservationService.release(request);
        return Result.ok();
    }
}
