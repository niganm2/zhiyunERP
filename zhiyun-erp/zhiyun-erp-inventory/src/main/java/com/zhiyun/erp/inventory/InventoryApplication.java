package com.zhiyun.erp.inventory;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 库存服务启动类：所有出入库写操作的唯一入口。
 * 开启 Feign 扫描：查询库存时通过 PlatformClient 补齐物料 / 仓库 / 货位名称。
 */
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.zhiyun.erp.api.client")
@MapperScan("com.zhiyun.erp.inventory.mapper")
@SpringBootApplication(scanBasePackages = "com.zhiyun.erp")
public class InventoryApplication {

    public static void main(String[] args) {
        SpringApplication.run(InventoryApplication.class, args);
    }
}
