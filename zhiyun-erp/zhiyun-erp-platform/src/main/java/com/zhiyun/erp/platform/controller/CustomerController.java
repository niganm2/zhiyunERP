package com.zhiyun.erp.platform.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.api.dto.CustomerDTO;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.platform.dto.CustomerQuery;
import com.zhiyun.erp.platform.dto.CustomerSaveDTO;
import com.zhiyun.erp.platform.service.CustomerService;
import com.zhiyun.erp.platform.vo.CustomerVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 客户接口：客户档案维护 + 启用客户下拉。
 */
@RestController
@RequestMapping("/api/platform/customer")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerService customerService;

    /**
     * 分页查询客户。
     * GET /api/platform/customer/page?keyword=&status=&pageNo=1&pageSize=10
     */
    @GetMapping("/page")
    public Result<PageResult<CustomerVO>> page(@Valid CustomerQuery query) {
        return Result.ok(customerService.page(query));
    }

    /**
     * 启用客户列表：销售订单选择客户时使用。
     */
    @GetMapping("/options")
    public Result<List<CustomerDTO>> options() {
        return Result.ok(customerService.listEnabled());
    }

    /**
     * 新增客户，返回新生成的雪花 ID（序列化为字符串）。
     */
    @SaCheckPermission("md:customer:add")
    @PostMapping
    public Result<Long> create(@Valid @RequestBody CustomerSaveDTO dto) {
        return Result.ok(customerService.save(dto));
    }

    /**
     * 修改客户。DTO 中必须带 id。
     */
    @SaCheckPermission("md:customer:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody CustomerSaveDTO dto) {
        customerService.update(dto);
        return Result.ok();
    }

    /**
     * 启用 / 停用。status=1 启用，status=0 停用。
     */
    @SaCheckPermission("md:customer:edit")
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable("id") Long id,
                                     @RequestParam("status") Integer status) {
        customerService.changeStatus(id, status);
        return Result.ok();
    }

    /**
     * 删除客户（逻辑删除）。
     */
    @SaCheckPermission("md:customer:delete")
    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable("id") Long id) {
        customerService.delete(id);
        return Result.ok();
    }
}
