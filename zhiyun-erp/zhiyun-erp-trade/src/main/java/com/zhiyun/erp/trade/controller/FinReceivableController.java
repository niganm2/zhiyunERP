package com.zhiyun.erp.trade.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.trade.dto.FinReceivableQuery;
import com.zhiyun.erp.trade.dto.FinReceivableSaveDTO;
import com.zhiyun.erp.trade.service.FinReceivableService;
import com.zhiyun.erp.trade.vo.FinReceivableVO;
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
 * 应收单接口。
 * 路径统一以 /api/trade/finance/receivable 开头。
 */
@RestController
@RequestMapping("/api/trade/finance/receivable")
@RequiredArgsConstructor
@Validated
public class FinReceivableController {

    private final FinReceivableService finReceivableService;

    /**
     * 分页查询应收单。
     */
    @GetMapping("/page")
    public Result<PageResult<FinReceivableVO>> page(@Valid FinReceivableQuery query) {
        return Result.ok(finReceivableService.page(query));
    }

    /**
     * 查询应收单详情。
     */
    @GetMapping("/{id}")
    public Result<FinReceivableVO> detail(@PathVariable("id") Long id) {
        return Result.ok(finReceivableService.getDetail(id));
    }

    /**
     * 查询所有未收清应收（status 0/1），前端核销时选择。
     */
    @GetMapping("/unreceived")
    public Result<List<FinReceivableVO>> listUnreceived() {
        return Result.ok(finReceivableService.listUnreceived());
    }

    /**
     * 新增应收单，返回主键。
     */
    @SaCheckPermission("trade:fin:receivable:add")
    @PostMapping
    public Result<Long> save(@Valid @RequestBody FinReceivableSaveDTO dto) {
        return Result.ok(finReceivableService.save(dto));
    }

    /**
     * 修改应收单：只有未收款（0）可改。
     */
    @SaCheckPermission("trade:fin:receivable:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody FinReceivableSaveDTO dto) {
        finReceivableService.update(dto);
        return Result.ok();
    }

    /**
     * 作废应收单：0/1 → 3。已收清不能作废。
     */
    @SaCheckPermission("trade:fin:receivable:void")
    @PutMapping("/{id}/void")
    public Result<Void> voided(@PathVariable("id") Long id) {
        finReceivableService.voided(id);
        return Result.ok();
    }

    /**
     * 删除应收单：只有未收款可删。
     */
    @SaCheckPermission("trade:fin:receivable:delete")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        finReceivableService.delete(id);
        return Result.ok();
    }
}
