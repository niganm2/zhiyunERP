package com.zhiyun.erp.inventory.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 插件配置。
 * inv_stock 有 version 列，必须装乐观锁插件，否则 @Version 不生效，并发入库会丢更新。
 */
@Configuration
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();

        // 乐观锁：updateById 时自动追加 version=? 并把 version+1，返回 0 行即代表被别人改过
        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());

        // 分页：作用于 selectPage / selectMapsPage，不装该插件分页参数不会生效
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        // 单页上限，防止前端传 pageSize=100000 拖垮数据库
        pagination.setMaxLimit(500L);
        // 页码越界时返回空数据，而不是自动回到第一页
        pagination.setOverflow(false);
        interceptor.addInnerInterceptor(pagination);

        return interceptor;
    }
}
