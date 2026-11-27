package com.zhiyun.erp.production;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 生产服务启动类：工单 / 领料 / 完工 / MRP。
 * 开启 Feign 用于调用 erp-platform（物料 / 仓库 / 货位）与 erp-inventory（领料出库、完工入库）。
 */
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.zhiyun.erp.api.client")
@MapperScan("com.zhiyun.erp.production.mapper")
@SpringBootApplication(scanBasePackages = "com.zhiyun.erp")
public class ProductionApplication {

    public static void main(String[] args) {
        SpringApplication.run(ProductionApplication.class, args);
    }
}
