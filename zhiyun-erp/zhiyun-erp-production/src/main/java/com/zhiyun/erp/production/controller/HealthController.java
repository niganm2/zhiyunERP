package com.zhiyun.erp.production.controller;

import com.zhiyun.erp.common.api.Result;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 骨架自检接口，用于确认服务注册与链路连通。
 */
@RestController
@RequestMapping("/api/production")
public class HealthController {

    @Value("${spring.application.name}")
    private String applicationName;

    @GetMapping("/health")
    public Result<Map<String, String>> health() {
        return Result.ok(Map.of(
                "service", applicationName,
                "status", "UP"
        ));
    }
}
