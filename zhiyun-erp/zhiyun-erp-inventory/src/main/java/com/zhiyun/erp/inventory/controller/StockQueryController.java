package com.zhiyun.erp.inventory.controller;

import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.api.dto.MaterialAvailabilityDTO;
import com.zhiyun.erp.api.dto.MaterialCostDTO;
import com.zhiyun.erp.inventory.dto.ReservationQuery;
import com.zhiyun.erp.inventory.dto.StockQuery;
import com.zhiyun.erp.inventory.dto.StockTxnQuery;
import com.zhiyun.erp.inventory.service.StockQueryService;
import com.zhiyun.erp.inventory.vo.ReservationVO;
import com.zhiyun.erp.inventory.vo.StockTxnVO;
import com.zhiyun.erp.inventory.vo.StockVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 库存查询接口：只读，供前端库存余额与台账页面使用。
 * 网关按 /api/inventory/** 路由到本服务。
 */
@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
@Validated
public class StockQueryController {

    private final StockQueryService stockQueryService;

    /**
     * 库存余额分页查询。
     */
    @GetMapping("/stock/page")
    public Result<PageResult<StockVO>> page(@Valid StockQuery query) {
        return Result.ok(stockQueryService.page(query));
    }

    /**
     * 库存台账分页查询。
     */
    @GetMapping("/txn/page")
    public Result<PageResult<StockTxnVO>> txnPage(@Valid StockTxnQuery query) {
        return Result.ok(stockQueryService.txnPage(query));
    }

    /**
     * 库存预占分页查询：查看各单据占用库存的情况。
     */
    @GetMapping("/reservation/page")
    public Result<PageResult<ReservationVO>> reservationPage(@Valid ReservationQuery query) {
        return Result.ok(stockQueryService.reservationPage(query));
    }

    /**
     * 物料均价查询：供生产完工入库按领料成本估算成品单位成本，materialIds 逗号分隔。
     */
    @GetMapping("/stock/avg-cost")
    public Result<List<MaterialCostDTO>> avgCosts(@RequestParam("warehouseId") Long warehouseId,
                                                  @RequestParam("materialIds") String materialIds) {
        return Result.ok(stockQueryService.listAvgCosts(warehouseId, materialIds));
    }

    /**
     * 物料可用量查询：供 MRP 运算扣减库存，materialIds 逗号分隔，跨仓库汇总。
     */
    @GetMapping("/stock/availability")
    public Result<List<MaterialAvailabilityDTO>> availability(@RequestParam("materialIds") String materialIds) {
        return Result.ok(stockQueryService.listAvailability(materialIds));
    }
}
