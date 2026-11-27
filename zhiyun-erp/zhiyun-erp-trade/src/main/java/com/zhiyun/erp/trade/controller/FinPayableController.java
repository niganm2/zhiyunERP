package com.zhiyun.erp.trade.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.trade.dto.FinPayableQuery;
import com.zhiyun.erp.trade.dto.FinPayableSaveDTO;
import com.zhiyun.erp.trade.service.FinPayableService;
import com.zhiyun.erp.trade.vo.FinPayableVO;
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

import java.util.List;

/**
 * 应付单接口。
 * 路径统一以 /api/trade/finance/payable 开头。
 */
@RestController
@RequestMapping("/api/trade/finance/payable")
@RequiredArgsConstructor
@Validated
public class FinPayableController {

    private final FinPayableService finPayableService;

    /**
     * 分页查询应付单。
     */
    @GetMapping("/page")
    public Result<PageResult<FinPayableVO>> page(@Valid FinPayableQuery query) {
        return Result.ok(finPayableService.page(query));
    }

    /**
     * 查询应付单详情。
     */
    @GetMapping("/{id}")
    public Result<FinPayableVO> detail(@PathVariable("id") Long id) {
        return Result.ok(finPayableService.getDetail(id));
    }

    /**
     * 查询所有未付清应付（status 0/1），前端核销时选择。
     */
    @GetMapping("/unpaid")
    public Result<List<FinPayableVO>> listUnpaid() {
        return Result.ok(finPayableService.listUnpaid());
    }

    /**
     * 新增应付单，返回主键。
     */
    @SaCheckPermission("trade:fin:payable:add")
    @PostMapping
    public Result<Long> save(@Valid @RequestBody FinPayableSaveDTO dto) {
        return Result.ok(finPayableService.save(dto));
    }

    /**
     * 修改应付单：只有未付款（0）可改。
     */
    @SaCheckPermission("trade:fin:payable:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody FinPayableSaveDTO dto) {
        finPayableService.update(dto);
        return Result.ok();
    }

    /**
     * 作废应付单：0/1 → 3。已付清不能作废。
     */
    @SaCheckPermission("trade:fin:payable:void")
    @PutMapping("/{id}/void")
    public Result<Void> voided(@PathVariable("id") Long id) {
        finPayableService.voided(id);
        return Result.ok();
    }

    /**
     * 删除应付单：只有未付款可删。
     */
    @SaCheckPermission("trade:fin:payable:delete")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        finPayableService.delete(id);
        return Result.ok();
    }
}
