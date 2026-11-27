package com.zhiyun.erp.common.cache;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * 共享 Redis 缓存配置：缓存「修改频率低」的主数据查询，减少 MySQL 直查与跨服务 Feign 调用。
 * <p>
 * 放在 common 中由各业务服务统一复用；未引入 spring-data-redis 的模块（如纯 WebFlux 网关）
 * 通过 {@code @ConditionalOnClass} 自动跳过。
 */
@Configuration
@EnableCaching
@ConditionalOnClass(RedisConnectionFactory.class)
public class RedisCacheConfig {

    /** 缓存键统一前缀，便于在 Redis 中按前缀排查与清理 */
    private static final String KEY_PREFIX = "erp:cache:";

    /** 默认兜底过期时间：平台侧写操作会即时失效，TTL 仅用于防止脏数据长期残留 */
    private static final Duration DEFAULT_TTL = Duration.ofMinutes(10);

    /**
     * 跨服务选项缓存：调用方无法感知主数据变更，用 60 秒短 TTL 限制脏读窗口。
     */
    private static final Map<String, Duration> SHORT_TTL_CACHES = new HashMap<>();

    static {
        SHORT_TTL_CACHES.put("frontMaterialOptions", Duration.ofSeconds(60));
        SHORT_TTL_CACHES.put("frontWarehouseOptions", Duration.ofSeconds(60));
        SHORT_TTL_CACHES.put("frontLocationOptions", Duration.ofSeconds(60));
        SHORT_TTL_CACHES.put("frontBomOptions", Duration.ofSeconds(60));
        SHORT_TTL_CACHES.put("frontSupplierPriceDefaults", Duration.ofSeconds(60));
    }

    @Bean
    @ConditionalOnMissingBean(CacheManager.class)
    public CacheManager cacheManager(RedisConnectionFactory connectionFactory) {
        RedisCacheConfiguration base = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(DEFAULT_TTL)
                .disableCachingNullValues()
                .prefixCacheNameWith(KEY_PREFIX)
                .serializeKeysWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new GenericJackson2JsonRedisSerializer(cacheObjectMapper())));

        Map<String, RedisCacheConfiguration> perCache = new HashMap<>();
        SHORT_TTL_CACHES.forEach((name, ttl) -> perCache.put(name, base.entryTtl(ttl)));

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(base)
                .withInitialCacheConfigurations(perCache)
                .build();
    }

    /**
     * 缓存专用 ObjectMapper：
     * 1. 注册 JavaTimeModule —— 返回对象含 LocalDateTime（createTime/updateTime），否则序列化失败；
     * 2. 开启默认类型信息 —— 反序列化时才能还原 PageResult / VO 的具体类型；
     * 3. 时间按 ISO 字符串写入，避免时间戳可读性差。
     * <p>
     * 注意：被缓存集合必须是 ArrayList 这类可实例化类型，
     * List.of() / Stream.toList() 得到的 ImmutableCollections 无法反序列化。
     */
    private ObjectMapper cacheObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapper.activateDefaultTyping(
                BasicPolymorphicTypeValidator.builder().allowIfBaseType(Object.class).build(),
                ObjectMapper.DefaultTyping.NON_FINAL,
                JsonTypeInfo.As.PROPERTY);
        return mapper;
    }
}
