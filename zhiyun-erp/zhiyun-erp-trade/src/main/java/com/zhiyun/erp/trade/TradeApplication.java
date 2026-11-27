package com.zhiyun.erp.trade;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 交易服务启动类：采购 / 销售 / 财务，通过 msg_outbox 保证跨服务消息不丢。
 * basePackages 指向 erp-api 里的 Feign 客户端接口包，否则启动时扫描不到 PlatformClient。
 */
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.zhiyun.erp.api.client")
@MapperScan("com.zhiyun.erp.trade.mapper")
@SpringBootApplication(scanBasePackages = "com.zhiyun.erp")
public class TradeApplication {

    public static void main(String[] args) {
        SpringApplication.run(TradeApplication.class, args);
    }
}
