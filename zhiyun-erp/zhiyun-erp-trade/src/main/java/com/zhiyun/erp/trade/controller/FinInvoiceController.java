package com.zhiyun.erp.trade.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.trade.dto.FinInvoiceQuery;
import com.zhiyun.erp.trade.dto.FinInvoiceSaveDTO;
import com.zhiyun.erp.trade.service.FinInvoiceService;
import com.zhiyun.erp.trade.vo.FinInvoiceVO;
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
 * 发票接口。
 * 路径统一以 /api/trade/finance/invoice 开头。
 */
@RestController
@RequestMapping("/api/trade/finance/invoice")
@RequiredArgsConstructor
@Validated
public class FinInvoiceController {

    private final FinInvoiceService finInvoiceService;

    /**
     * 分页查询发票。
     */
    @GetMapping("/page")
    public Result<PageResult<FinInvoiceVO>> page(@Valid FinInvoiceQuery query) {
        return Result.ok(finInvoiceService.page(query));
    }

    /**
     * 查询发票详情。
     */
    @GetMapping("/{id}")
    public Result<FinInvoiceVO> detail(@PathVariable("id") Long id) {
        return Result.ok(finInvoiceService.getDetail(id));
    }

    /**
     * 新增发票，返回主键。
     */
    @SaCheckPermission("trade:inv:add")
    @PostMapping
    public Result<Long> save(@Valid @RequestBody FinInvoiceSaveDTO dto) {
        return Result.ok(finInvoiceService.save(dto));
    }

    /**
     * 修改发票：草稿/待审核可改。
     */
    @SaCheckPermission("trade:inv:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody FinInvoiceSaveDTO dto) {
        finInvoiceService.update(dto);
        return Result.ok();
    }

    /**
     * 审核发票：草稿/待审核 → 已审核。
     */
    @SaCheckPermission("trade:inv:audit")
    @PutMapping("/{id}/audit")
    public Result<Void> audit(@PathVariable("id") Long id) {
        finInvoiceService.audit(id);
        return Result.ok();
    }

    /**
     * 作废发票：草稿/待审核/已审核 可作废，已核销不可。
     */
    @SaCheckPermission("trade:inv:void")
    @PutMapping("/{id}/void")
    public Result<Void> voided(@PathVariable("id") Long id) {
        finInvoiceService.voided(id);
        return Result.ok();
    }

    /**
     * 删除发票：只有草稿可删。
     */
    @SaCheckPermission("trade:inv:delete")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        finInvoiceService.delete(id);
        return Result.ok();
    }
}
