package com.zhiyun.erp.trade.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 单据号生成器：基于 Redis INCR 保证多实例并发下不重号。
 * 采购单号格式：PO + yyyyMMdd + 4 位流水，如 PO202611060001；
 * 采购入库单号格式：PI + yyyyMMdd + 4 位流水，如 PI202611070001。
 */
@Service
@RequiredArgsConstructor
public class DocNoService {

    /** 采购单号 Redis key 前缀，后面拼日期，按天分桶 */
    private static final String PURCHASE_KEY_PREFIX = "erp:doc:purchase:";

    /** 采购入库单号 Redis key 前缀，与采购单号分开计数，互不影响 */
    private static final String INBOUND_KEY_PREFIX = "erp:doc:pur_inbound:";

    /** 销售单号 Redis key 前缀，与采购 / 入库分开计数 */
    private static final String SALES_KEY_PREFIX = "erp:doc:sal_order:";

    /** 销售出库单号 Redis key 前缀 */
    private static final String OUTBOUND_KEY_PREFIX = "erp:doc:sal_outbound:";

    /** 日期格式：年月日，用于单号中段 */
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");

    /** 流水号保留天数：2 天足够覆盖当天及跨零点补录场景，过期后 key 自动清理 */
    private static final Duration KEY_TTL = Duration.ofDays(2);

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * 生成下一个采购单号。
     * INCR 是原子操作，多个实例同时调用也不会拿到重复流水号。
     */
    public String nextPurchaseOrderNo() {
        String date = LocalDate.now().format(DATE_FORMATTER);
        String key = PURCHASE_KEY_PREFIX + date;

        Long seq = stringRedisTemplate.opsForValue().increment(key);
        // 首次 INCR 后 key 没有过期时间，这里补上；后续递增不会重置 TTL
        if (seq != null && seq == 1L) {
            stringRedisTemplate.expire(key, KEY_TTL);
        }

        // %04d 不足 4 位补零；超过 9999 时自然变成 5 位，不会截断
        return "PO" + date + String.format("%04d", seq == null ? 1L : seq);
    }

    /**
     * 生成下一个采购入库单号：PI + yyyyMMdd + 4 位流水。
     * 与采购单号使用不同 key，各自独立计数。
     */
    public String nextInboundNo() {
        String date = LocalDate.now().format(DATE_FORMATTER);
        String key = INBOUND_KEY_PREFIX + date;

        Long seq = stringRedisTemplate.opsForValue().increment(key);
        // 首次 INCR 后 key 没有过期时间，这里补上；后续递增不会重置 TTL
        if (seq != null && seq == 1L) {
            stringRedisTemplate.expire(key, KEY_TTL);
        }

        return "PI" + date + String.format("%04d", seq == null ? 1L : seq);
    }

    /**
     * 生成下一个销售单号：SO + yyyyMMdd + 4 位流水。
     * 与采购 / 入库单号使用不同 key，各自独立计数。
     */
    public String nextSalesOrderNo() {
        String date = LocalDate.now().format(DATE_FORMATTER);
        String key = SALES_KEY_PREFIX + date;

        Long seq = stringRedisTemplate.opsForValue().increment(key);
        // 首次 INCR 后 key 没有过期时间，这里补上；后续递增不会重置 TTL
        if (seq != null && seq == 1L) {
            stringRedisTemplate.expire(key, KEY_TTL);
        }

        return "SO" + date + String.format("%04d", seq == null ? 1L : seq);
    }

    /**
     * 生成下一个销售出库单号：SO-OUT + yyyyMMdd + 4 位流水。
     * 与销售单号使用不同 key，各自独立计数。
     */
    public String nextOutboundNo() {
        String date = LocalDate.now().format(DATE_FORMATTER);
        String key = OUTBOUND_KEY_PREFIX + date;

        Long seq = stringRedisTemplate.opsForValue().increment(key);
        // 首次 INCR 后 key 没有过期时间，这里补上；后续递增不会重置 TTL
        if (seq != null && seq == 1L) {
            stringRedisTemplate.expire(key, KEY_TTL);
        }

        return "SO-OUT" + date + String.format("%04d", seq == null ? 1L : seq);
    }
}
