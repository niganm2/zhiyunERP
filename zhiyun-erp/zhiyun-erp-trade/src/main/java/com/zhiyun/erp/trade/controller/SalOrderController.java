package com.zhiyun.erp.trade.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.api.dto.SalesDemandDTO;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.trade.dto.SalOrderQuery;
import com.zhiyun.erp.trade.dto.SalOrderSaveDTO;
import com.zhiyun.erp.trade.service.SalOrderService;
import com.zhiyun.erp.trade.vo.SalOrderVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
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
import java.util.List;

/**
 * 销售订单接口。
 * 路径统一以 /api/trade/sales/order 开头，网关按 /api/trade/** 路由到本服务。
 * 所有 @PathVariable 显式写参数名：父 POM 虽已开启 -parameters，显式命名更稳妥。
 */
@RestController
@RequestMapping("/api/trade/sales/order")
@RequiredArgsConstructor
@Validated
public class SalOrderController {

    private final SalOrderService salOrderService;

    /**
     * 分页查询销售订单。
     */
    @GetMapping("/page")
    public Result<PageResult<SalOrderVO>> page(@Valid SalOrderQuery query) {
        return Result.ok(salOrderService.page(query));
    }

    /**
     * MRP 独立需求：已审核 / 部分出库销售订单的未发货明细，供生产服务运算。
     * dateTo 为空表示不限交货日期。
     */
    @GetMapping("/mrp-demand")
    public Result<List<SalesDemandDTO>> mrpDemand(
            @RequestParam(value = "dateTo", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
        return Result.ok(salOrderService.listMrpDemand(dateTo));
    }

    /**
     * 查询销售订单详情，含明细行。
     */
    @GetMapping("/{id}")
    public Result<SalOrderVO> detail(@PathVariable("id") Long id) {
        return Result.ok(salOrderService.getDetail(id));
    }

    /**
     * 新增销售订单草稿，返回主键。
     */
    @SaCheckPermission("trade:so:add")
    @PostMapping
    public Result<Long> save(@Valid @RequestBody SalOrderSaveDTO dto) {
        return Result.ok(salOrderService.save(dto));
    }

    /**
     * 修改销售订单：只有草稿可改，明细全量替换。
     */
    @SaCheckPermission("trade:so:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody SalOrderSaveDTO dto) {
        salOrderService.update(dto);
        return Result.ok();
    }

    /**
     * 审核销售订单：信用额度校验 + 库存预占（可选，allowShortage=true 时跳过）通过后 0 → 1。
     * warehouseId 为发货仓库，预占按仓库级可用量校验。allowShortage=true 时允许缺货下单，
     * 订单进入已审核状态后 MRP 能感知未发货需求并生成生产建议。
     */
    @SaCheckPermission("trade:so:audit")
    @PutMapping("/{id}/audit")
    public Result<Void> audit(@PathVariable("id") Long id,
                              @RequestParam("warehouseId") @NotNull(message = "发货仓库不能为空") Long warehouseId,
                              @RequestParam(value = "allowShortage", required = false) Boolean allowShortage) {
        salOrderService.audit(id, warehouseId, allowShortage);
        return Result.ok();
    }

    /**
     * 关闭销售订单：已审核 / 部分出库 → 已关闭，按订单发货仓库整单释放剩余库存预占。
     */
    @SaCheckPermission("trade:so:close")
    @PutMapping("/{id}/close")
    public Result<Void> close(@PathVariable("id") Long id) {
        salOrderService.close(id);
        return Result.ok();
    }

    /**
     * 删除销售订单：只有草稿可删，主表逻辑删除 + 明细物理删除。
     */
    @SaCheckPermission("trade:so:delete")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        salOrderService.delete(id);
        return Result.ok();
    }
}
