package com.zhiyun.erp.trade.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.trade.dto.FinSettlementQuery;
import com.zhiyun.erp.trade.dto.FinSettlementSaveDTO;
import com.zhiyun.erp.trade.service.FinSettlementService;
import com.zhiyun.erp.trade.vo.FinSettlementVO;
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
 * 收付款单接口。
 * 路径统一以 /api/trade/finance/settlement 开头。
 */
@RestController
@RequestMapping("/api/trade/finance/settlement")
@RequiredArgsConstructor
@Validated
public class FinSettlementController {

    private final FinSettlementService finSettlementService;

    /**
     * 分页查询收付款单。
     */
    @GetMapping("/page")
    public Result<PageResult<FinSettlementVO>> page(@Valid FinSettlementQuery query) {
        return Result.ok(finSettlementService.page(query));
    }

    /**
     * 查询收付款单详情。
     */
    @GetMapping("/{id}")
    public Result<FinSettlementVO> detail(@PathVariable("id") Long id) {
        return Result.ok(finSettlementService.getDetail(id));
    }

    /**
     * 新增收付款单草稿，返回主键。
     */
    @SaCheckPermission("trade:fin:settlement:add")
    @PostMapping
    public Result<Long> save(@Valid @RequestBody FinSettlementSaveDTO dto) {
        return Result.ok(finSettlementService.save(dto));
    }

    /**
     * 修改收付款单：只有草稿可改。
     */
    @SaCheckPermission("trade:fin:settlement:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody FinSettlementSaveDTO dto) {
        finSettlementService.update(dto);
        return Result.ok();
    }

    /**
     * 确认收付款单：0 → 1 已确认。
     */
    @SaCheckPermission("trade:fin:settlement:confirm")
    @PutMapping("/{id}/confirm")
    public Result<Void> confirm(@PathVariable("id") Long id) {
        finSettlementService.confirm(id);
        return Result.ok();
    }

    /**
     * 作废收付款单：0/1 → 3 已作废。已核销不可作废。
     */
    @SaCheckPermission("trade:fin:settlement:cancel")
    @PutMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable("id") Long id) {
        finSettlementService.cancel(id);
        return Result.ok();
    }

    /**
     * 删除收付款单：只有草稿可删，逻辑删除。
     */
    @SaCheckPermission("trade:fin:settlement:delete")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        finSettlementService.delete(id);
        return Result.ok();
    }
}
