package com.zhiyun.erp.production.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 生产模块单号生成器：基于 Redis INCR 生成当日流水号。
 * key 格式 erp:doc:{单据类型}:{yyyyMMdd}，首次生成时设置 2 天过期，避免历史 key 无限堆积。
 * 多实例部署时 Redis 的原子自增保证单号不重复。
 */
@Service
@RequiredArgsConstructor
public class DocNoService {

    /** 工单号 key 前缀 */
    private static final String WORK_ORDER_KEY_PREFIX = "erp:doc:prd_work_order:";

    /** 领料单号 key 前缀 */
    private static final String ISSUE_KEY_PREFIX = "erp:doc:prd_issue:";

    /** 完工单号 key 前缀 */
    private static final String COMPLETION_KEY_PREFIX = "erp:doc:prd_completion:";

    /** MRP 运算单号 key 前缀 */
    private static final String MRP_RUN_KEY_PREFIX = "erp:doc:prd_mrp_run:";

    /** 日期格式：yyyyMMdd */
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");

    /** key 过期时间：2 天，足够覆盖单日高峰且不会长期占用内存 */
    private static final Duration KEY_TTL = Duration.ofDays(2);

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * 生成工单号：WO + yyyyMMdd + 4 位流水，例如 WO202611090001。
     */
    public String nextWorkOrderNo() {
        String date = LocalDate.now().format(DATE_FORMATTER);
        String key = WORK_ORDER_KEY_PREFIX + date;
        Long seq = stringRedisTemplate.opsForValue().increment(key);
        if (seq != null && seq == 1L) {
            stringRedisTemplate.expire(key, KEY_TTL);
        }
        return "WO" + date + String.format("%04d", seq == null ? 1L : seq);
    }

    /**
     * 生成领料单号：MI + yyyyMMdd + 4 位流水，例如 MI202611090001。
     */
    public String nextIssueNo() {
        String date = LocalDate.now().format(DATE_FORMATTER);
        String key = ISSUE_KEY_PREFIX + date;
        Long seq = stringRedisTemplate.opsForValue().increment(key);
        if (seq != null && seq == 1L) {
            stringRedisTemplate.expire(key, KEY_TTL);
        }
        return "MI" + date + String.format("%04d", seq == null ? 1L : seq);
    }

    /**
     * 生成完工单号：PC + yyyyMMdd + 4 位流水，例如 PC202611090001。
     */
    public String nextCompletionNo() {
        String date = LocalDate.now().format(DATE_FORMATTER);
        String key = COMPLETION_KEY_PREFIX + date;
        Long seq = stringRedisTemplate.opsForValue().increment(key);
        if (seq != null && seq == 1L) {
            stringRedisTemplate.expire(key, KEY_TTL);
        }
        return "PC" + date + String.format("%04d", seq == null ? 1L : seq);
    }

    /**
     * 生成 MRP 运算单号：MRP + yyyyMMdd + 4 位流水，例如 MRP202611090001。
     */
    public String nextMrpRunNo() {
        String date = LocalDate.now().format(DATE_FORMATTER);
        String key = MRP_RUN_KEY_PREFIX + date;
        Long seq = stringRedisTemplate.opsForValue().increment(key);
        if (seq != null && seq == 1L) {
            stringRedisTemplate.expire(key, KEY_TTL);
        }
        return "MRP" + date + String.format("%04d", seq == null ? 1L : seq);
    }
}
