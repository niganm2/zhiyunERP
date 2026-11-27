package com.zhiyun.erp.trade.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.trade.dto.FinWriteOffQuery;
import com.zhiyun.erp.trade.dto.FinWriteOffSaveDTO;
import com.zhiyun.erp.trade.service.FinWriteOffService;
import com.zhiyun.erp.trade.vo.FinWriteOffVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 核销接口。
 * 路径统一以 /api/trade/finance/writeoff 开头。
 */
@RestController
@RequestMapping("/api/trade/finance/writeoff")
@RequiredArgsConstructor
@Validated
public class FinWriteOffController {

    private final FinWriteOffService finWriteOffService;

    /**
     * 分页查询核销单。
     */
    @GetMapping("/page")
    public Result<PageResult<FinWriteOffVO>> page(@Valid FinWriteOffQuery query) {
        return Result.ok(finWriteOffService.page(query));
    }

    /**
     * 查询核销详情（主表 + 明细 + targetNo）。
     */
    @GetMapping("/{id}")
    public Result<FinWriteOffVO> detail(@PathVariable("id") Long id) {
        return Result.ok(finWriteOffService.getDetail(id));
    }

    /**
     * 执行核销。请求体包含主表字段 + lines 明细。
     */
    @SaCheckPermission("trade:fin:writeoff:add")
    @PostMapping
    public Result<Long> writeOff(@Valid @RequestBody FinWriteOffSaveDTO dto) {
        return Result.ok(finWriteOffService.writeOff(dto));
    }

    /**
     * 反核销：物理删除核销单、回退应收/应付余额、结算单回退为已确认。
     */
    @SaCheckPermission("trade:fin:writeoff:delete")
    @DeleteMapping("/{id}")
    public Result<Void> reverse(@PathVariable("id") Long id) {
        finWriteOffService.reverse(id);
        return Result.ok();
    }
}
