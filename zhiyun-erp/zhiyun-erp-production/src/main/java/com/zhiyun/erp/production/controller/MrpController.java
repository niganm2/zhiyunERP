package com.zhiyun.erp.production.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.production.dto.MrpBatchPurchaseDTO;
import com.zhiyun.erp.production.dto.MrpBatchWorkOrderDTO;
import com.zhiyun.erp.production.dto.MrpConvertDTO;
import com.zhiyun.erp.production.dto.MrpRunDTO;
import com.zhiyun.erp.production.dto.MrpRunQuery;
import com.zhiyun.erp.production.dto.MrpSupplierBatchPurchaseDTO;
import com.zhiyun.erp.production.dto.MrpToWorkOrderDTO;
import com.zhiyun.erp.production.service.MrpService;
import com.zhiyun.erp.production.vo.MrpBatchResultVO;
import com.zhiyun.erp.production.vo.MrpResultVO;
import com.zhiyun.erp.production.vo.MrpRunVO;
import com.zhiyun.erp.production.vo.MrpSupplierBatchResultVO;
import com.zhiyun.erp.production.vo.MrpToWorkOrderVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * MRP 运算接口：按销售需求 + BOM + 库存可用量计算净需求，生成采购 / 生产建议。
 * 运算结果落表（批次 + 建议明细），支持历史查询；建议转单后回写转单标记，避免重复转单。
 */
@RestController
@RequestMapping("/api/production/mrp")
@RequiredArgsConstructor
@Validated
public class MrpController {

    private final MrpService mrpService;

    /**
     * 执行 MRP 运算，返回批次号与建议明细（建议行带主键与转单状态）。
     */
    @SaCheckPermission("prd:mrp:run")
    @PostMapping("/run")
    public Result<MrpResultVO> run(@Valid @RequestBody MrpRunDTO dto) {
        return Result.ok(mrpService.run(dto));
    }

    /**
     * 分页查询 MRP 运算历史（只返回批次统计）。
     */
    @GetMapping("/run/page")
    public Result<PageResult<MrpRunVO>> page(@Valid MrpRunQuery query) {
        return Result.ok(mrpService.page(query));
    }

    /**
     * 查询 MRP 运算详情（批次统计 + 建议明细，含转单状态）。
     */
    @GetMapping("/run/{id}")
    public Result<MrpRunVO> detail(@PathVariable("id") Long id) {
        return Result.ok(mrpService.getDetail(id));
    }

    /**
     * 生产建议转生产工单草稿：用料由该物料启用 BOM 自动展开；传 suggestionId 会回写转单标记。
     */
    @SaCheckPermission("prd:mrp:convert")
    @PostMapping("/to-work-order")
    public Result<MrpToWorkOrderVO> toWorkOrder(@Valid @RequestBody MrpToWorkOrderDTO dto) {
        return Result.ok(mrpService.toWorkOrder(dto));
    }

    /**
     * 批量转生产工单：每条建议生成一张工单，逐条独立事务，允许部分成功。
     */
    @SaCheckPermission("prd:mrp:convert")
    @PostMapping("/batch-to-work-order")
    public Result<MrpBatchResultVO> batchToWorkOrder(@Valid @RequestBody MrpBatchWorkOrderDTO dto) {
        return Result.ok(mrpService.batchToWorkOrder(dto));
    }

    /**
     * 批量转采购订单：多条采购建议合并为一张采购订单，整批成功或整批失败。
     */
    @SaCheckPermission("prd:mrp:convert")
    @PostMapping("/batch-to-purchase-order")
    public Result<MrpBatchResultVO> batchToPurchaseOrder(@Valid @RequestBody MrpBatchPurchaseDTO dto) {
        return Result.ok(mrpService.batchToPurchaseOrder(dto));
    }

    /**
     * 按供应商分组批量转采购单：同一供应商的建议合并为一张采购订单，每个供应商独立事务。
     */
    @SaCheckPermission("prd:mrp:convert")
    @PostMapping("/batch-to-purchase-order-by-supplier")
    public Result<MrpSupplierBatchResultVO> batchToPurchaseOrderBySupplier(
            @Valid @RequestBody MrpSupplierBatchPurchaseDTO dto) {
        return Result.ok(mrpService.batchToPurchaseOrderBySupplier(dto));
    }

    /**
     * 采购建议转单回写：采购订单由前端调用 trade 服务创建成功后，把订单号回写到建议行。
     */
    @SaCheckPermission("prd:mrp:update")
    @PutMapping("/suggestion/{id}/converted")
    public Result<Void> markConverted(@PathVariable("id") Long id, @Valid @RequestBody MrpConvertDTO dto) {
        mrpService.markConverted(id, dto);
        return Result.ok();
    }
}
