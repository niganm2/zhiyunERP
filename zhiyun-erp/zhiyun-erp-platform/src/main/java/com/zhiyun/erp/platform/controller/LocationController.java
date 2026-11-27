package com.zhiyun.erp.platform.controller;

import com.zhiyun.erp.api.dto.LocationOptionDTO;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.platform.service.LocationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 货位接口：目前只暴露启用货位下拉，供 trade 服务通过 Feign 调用。
 */
@RestController
@RequestMapping("/api/platform/location")
@RequiredArgsConstructor
public class LocationController {

    private final LocationService locationService;

    /**
     * 启用货位列表：采购入库单选择货位时使用，可按仓库过滤。
     */
    @GetMapping("/options")
    public Result<List<LocationOptionDTO>> options(
            @RequestParam(value = "warehouseId", required = false) Long warehouseId) {
        return Result.ok(locationService.listEnabled(warehouseId));
    }
}
