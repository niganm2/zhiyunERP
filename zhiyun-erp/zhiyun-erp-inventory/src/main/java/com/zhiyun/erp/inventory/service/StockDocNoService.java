package com.zhiyun.erp.inventory.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 台账流水号生成器：基于 Redis INCR 保证多实例并发下不重号。
 * 格式：TX + yyyyMMdd + 4 位流水，如 TX202611070001。
 */
@Service
@RequiredArgsConstructor
public class StockDocNoService {

    /** 台账流水号 Redis key 前缀，后面拼日期，按天分桶 */
    private static final String TXN_KEY_PREFIX = "erp:doc:stock_txn:";

    /** 日期格式：年月日，用于流水号中段 */
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");

    /** 流水号保留天数：2 天足够覆盖当天及跨零点补录场景，过期后 key 自动清理 */
    private static final Duration KEY_TTL = Duration.ofDays(2);

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * 生成下一个台账流水号。
     * INCR 是原子操作，多个实例同时调用也不会拿到重复流水号。
     */
    public String nextTxnNo() {
        String date = LocalDate.now().format(DATE_FORMATTER);
        String key = TXN_KEY_PREFIX + date;

        Long seq = stringRedisTemplate.opsForValue().increment(key);
        // 首次 INCR 后 key 没有过期时间，这里补上；后续递增不会重置 TTL
        if (seq != null && seq == 1L) {
            stringRedisTemplate.expire(key, KEY_TTL);
        }

        // %04d 不足 4 位补零；超过 9999 时自然变成 5 位，不会截断
        return "TX" + date + String.format("%04d", seq == null ? 1L : seq);
    }
}
