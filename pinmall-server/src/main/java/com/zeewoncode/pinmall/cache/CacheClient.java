package com.zeewoncode.pinmall.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * C 端热点数据缓存工具（Cache-Aside）
 */
@Slf4j
@Component
public class CacheClient {

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final boolean enabled;

    public CacheClient(StringRedisTemplate redisTemplate,
                       ObjectMapper objectMapper,
                       @Value("${app.cache.enabled:true}") boolean enabled) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
    }

    /**
     * 读缓存，任何异常都降级为 null（回查数据库）
     */
    public <T> T get(String key, TypeReference<T> type) {
        if (!enabled) {
            return null;
        }
        try {
            String json = redisTemplate.opsForValue().get(key);
            return json == null ? null : objectMapper.readValue(json, type);
        } catch (Exception e) {
            log.warn("读取缓存失败，降级查库，key={}", key, e);
            return null;
        }
    }

    /**
     * 写缓存，任何异常都只记录日志，不影响主流程
     */
    public void set(String key, Object value, Duration ttl) {
        if (!enabled) {
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(value);
            redisTemplate.opsForValue().set(key, json, ttl);
        } catch (Exception e) {
            log.warn("写入缓存失败，key={}", key, e);
        }
    }

    /**
     * 立即删除缓存
     */
    public void delete(String... keys) {
        if (!enabled || keys == null || keys.length == 0) {
            return;
        }
        try {
            redisTemplate.delete(List.of(keys));
        } catch (Exception e) {
            log.warn("删除缓存失败，keys={}", String.join(",", keys), e);
        }
    }

    /**
     * 事务提交后删除缓存；无事务时立即删除
     */
    public void deleteAfterCommit(String... keys) {
        if (!enabled || keys == null || keys.length == 0) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    delete(keys);
                }
            });
        } else {
            delete(keys);
        }
    }

    /**
     * 按前缀删除（用于店铺改名等需要清空全部商品详情的场景）
     * 使用 SCAN，禁止使用 KEYS
     */
    public void deleteByPrefix(String prefix) {
        if (!enabled) {
            return;
        }
        try {
            List<String> keys = new ArrayList<>();
            ScanOptions options = ScanOptions.scanOptions()
                    .match(prefix + "*")
                    .count(500)
                    .build();
            try (Cursor<String> cursor = redisTemplate.scan(options)) {
                cursor.forEachRemaining(keys::add);
            }
            if (!keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
        } catch (Exception e) {
            log.warn("按前缀删除缓存失败，prefix={}", prefix, e);
        }
    }

    /**
     * 基础 TTL + 0~60 秒随机抖动
     */
    public Duration jitter(Duration base) {
        return base.plusSeconds(ThreadLocalRandom.current().nextLong(0, 61));
    }
}
