package com.zhiyun.erp.platform.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.api.dto.SupplierPriceDefaultDTO;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.platform.dto.SupplierPriceQuery;
import com.zhiyun.erp.platform.dto.SupplierPriceSaveDTO;
import com.zhiyun.erp.platform.service.SupplierPriceService;
import com.zhiyun.erp.platform.vo.SupplierPriceVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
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
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 供应商价格接口：供应商价格档案维护 + MRP 默认供应商价格查询。
 */
@RestController
@RequestMapping("/api/platform/supplier-price")
@RequiredArgsConstructor
public class SupplierPriceController {

    private final SupplierPriceService supplierPriceService;

    /**
     * 分页查询供应商价格。
     * GET /api/platform/supplier-price/page?supplierId=&keyword=&status=&pageNo=1&pageSize=10
     */
    @GetMapping("/page")
    public Result<PageResult<SupplierPriceVO>> page(@Valid SupplierPriceQuery query) {
        return Result.ok(supplierPriceService.page(query));
    }

    /**
     * 新增供应商价格，返回新生成的雪花 ID（序列化为字符串）。
     */
    @SaCheckPermission("md:supplier-price:add")
    @PostMapping
    public Result<Long> create(@Valid @RequestBody SupplierPriceSaveDTO dto) {
        return Result.ok(supplierPriceService.save(dto));
    }

    /**
     * 修改供应商价格。DTO 中必须带 id。
     */
    @SaCheckPermission("md:supplier-price:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody SupplierPriceSaveDTO dto) {
        supplierPriceService.update(dto);
        return Result.ok();
    }

    /**
     * 启用 / 停用。status=1 启用，status=0 停用。
     */
    @SaCheckPermission("md:supplier-price:edit")
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable("id") Long id,
                                     @RequestParam("status") Integer status) {
        supplierPriceService.changeStatus(id, status);
        return Result.ok();
    }

    /**
     * 删除供应商价格。
     */
    @SaCheckPermission("md:supplier-price:delete")
    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable("id") Long id) {
        supplierPriceService.delete(id);
        return Result.ok();
    }

    /**
     * 精确匹配供应商对物料在指定日期的有效价格，供采购订单自动带价。
     * date 传 yyyy-MM-dd，为空时取当天；查不到时 data 为 null。
     */
    @GetMapping("/match")
    public Result<SupplierPriceVO> match(@RequestParam("supplierId") Long supplierId,
                                         @RequestParam("materialId") Long materialId,
                                         @RequestParam(value = "date", required = false) String date) {
        return Result.ok(supplierPriceService.match(supplierId, materialId, parseDate(date)));
    }

    /**
     * 物料默认供应商价格：date 传 yyyy-MM-dd，为空时取当天。
     * MRP 生成采购建议时据此回填建议供应商、单价与税率。
     */
    @GetMapping("/mrp-defaults")
    public Result<List<SupplierPriceDefaultDTO>> mrpDefaults(
            @RequestParam(value = "date", required = false) String date) {
        return Result.ok(supplierPriceService.listMrpDefaults(parseDate(date)));
    }

    /**
     * 解析 yyyy-MM-dd 日期参数，为空返回 null（由业务层取当天），格式错误抛 400。
     */
    private LocalDate parseDate(String date) {
        if (!StringUtils.hasText(date)) {
            return null;
        }
        try {
            return LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "日期格式应为 yyyy-MM-dd");
        }
    }
}
