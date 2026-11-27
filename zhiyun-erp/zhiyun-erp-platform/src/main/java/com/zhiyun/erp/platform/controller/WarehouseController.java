package com.zhiyun.erp.platform.controller;

import com.zhiyun.erp.api.dto.WarehouseDTO;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.platform.service.WarehouseService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 仓库接口：目前只暴露启用仓库下拉，供 trade 服务通过 Feign 调用。
 */
@RestController
@RequestMapping("/api/platform/warehouse")
@RequiredArgsConstructor
public class WarehouseController {

    private final WarehouseService warehouseService;

    /**
     * 启用仓库列表：采购入库单选择仓库时使用。
     */
    @GetMapping("/options")
    public Result<List<WarehouseDTO>> options() {
        return Result.ok(warehouseService.listEnabled());
    }
}
