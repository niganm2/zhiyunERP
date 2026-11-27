package com.zhiyun.erp.platform;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * 平台服务启动类：权限（erp_sys）+ 主数据（erp_md）。
 */
@EnableDiscoveryClient
@MapperScan("com.zhiyun.erp.platform.mapper")
@SpringBootApplication(scanBasePackages = "com.zhiyun.erp")
public class PlatformApplication {

    public static void main(String[] args) {
        SpringApplication.run(PlatformApplication.class, args);
    }
}
