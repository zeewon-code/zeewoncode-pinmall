package com.zeewoncode.pinmall.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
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
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * C 端热点数据缓存工具（Cache-Aside）
 */
@Slf4j
@Component
public class CacheClient {

    /** Redis 模板 */
    private final StringRedisTemplate redisTemplate;
    /** JSON 序列化工具 */
    private final ObjectMapper objectMapper;
    /** 缓存总开关，关闭后读写直接穿透数据库 */
    private final boolean enabled;
    /** Redisson 客户端，用于缓存击穿时的互斥锁 */
    private final RedissonClient redissonClient;
    /** 缓存操作指标注册表 */
    private final MeterRegistry meterRegistry;


    /**
     * 构造缓存客户端
     *
     * @param redisTemplate  Redis 操作模板
     * @param objectMapper   JSON 序列化工具
     * @param redissonClient 分布式锁客户端，用于缓存击穿时的互斥加载
     * @param enabled        缓存总开关，关闭后所有读写直接穿透到数据库
     * @param meterRegistry  指标注册表，用于统计缓存操作命中情况
     */
    public CacheClient(StringRedisTemplate redisTemplate,
                       ObjectMapper objectMapper,
                       RedissonClient redissonClient,
                       @Value("${app.cache.enabled:true}") boolean enabled,
                       MeterRegistry meterRegistry) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.redissonClient = redissonClient;
        this.meterRegistry = meterRegistry;

    }

    /**
     * 记录一次缓存操作指标，按操作类型与结果维度累加计数
     *
     * @param operation 操作类型，如 get / set / delete
     * @param result    操作结果，如 hit / miss / success / error
     */
    private void count(String operation, String result) {
        meterRegistry.counter("pinmall.cache.operations",
                "op", operation, "result", result).increment();
    }

    /** 空值缓存的占位内容，用于防止缓存穿透 */
    private static final String NULL_VALUE = "__NULL__";

    /**
     * 读缓存，任何异常都降级为 null（回查数据库）
     */
    public <T> T get(String key, TypeReference<T> type) {
        if (!enabled) {
            return null;
        }
        try {
            String json = redisTemplate.opsForValue().get(key);
            if (json == null || NULL_VALUE.equals(json)) {
                count("get", "miss");
                return null;
            }
            T value = objectMapper.readValue(json, type);
            count("get", "hit");
            return value;
        } catch (Exception e) {
            count("get", "error");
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
            count("set", "success");
        } catch (Exception e) {
            count("set", "error");
            log.warn("写入缓存失败，key={}", key, e);
        }
    }

    /**
     * 立即删除缓存，最多重试 3 次
     */
    public void delete(String... keys) {
        if (!enabled || keys == null || keys.length == 0) {
            return;
        }
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                redisTemplate.delete(List.of(keys));
                count("delete", "success");
                return;
            } catch (Exception e) {
                if (attempt == 3) {
                    count("delete", "error");
                    log.error("删除缓存失败，已重试 {} 次，等待 TTL 过期兜底, keys={}",
                            attempt, String.join(",", keys), e);
                } else {
                    log.warn("删除缓存失败，第 {} 次重试, keys={}",
                            attempt, String.join(",", keys), e);
                    try {
                        Thread.sleep(100L * attempt);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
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
                /**
                 * 事务提交后回调，此时数据库已持久化，再删除缓存避免脏数据回填
                 */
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
     * 基础 TTL + ±10%随机抖动
     */
    public Duration jitter(Duration base) {
        // ±10%
        double factor = 0.9 + ThreadLocalRandom.current().nextDouble(0.2);
        return Duration.ofMillis((long) (base.toMillis() * factor));
    }

    /**
     * 判断缓存是否为 __NULL__ （空值）
     */
    public boolean isNullCached(String key) {
        if (!enabled) return false;
        try {
            return NULL_VALUE.equals(redisTemplate.opsForValue().get(key));
        } catch (Exception e) {
            log.warn("读取空值缓存失败，key={}", key, e);
            return false;
        }
    }

    /**
     * 设置缓存为空值
     */
    public void setNull(String key, Duration ttl) {
        if (!enabled) return;
        try {
            redisTemplate.opsForValue().set(key, NULL_VALUE, ttl);
            count("setNull", "success");
        } catch (Exception e) {
            count("setNull", "error");
            log.warn("写入空值缓存失败，key={}", key, e);
        }
    }

    /**
     * 互斥锁，防止热点key缓存击穿
     */
    public <T> T getWithMutex(String key,
                              TypeReference<T> type,
                              Duration ttl,
                              Supplier<T> loader) {
        T cached = get(key, type);
        if (cached != null) return cached;
        if (!enabled) return loader.get();

        RLock lock = redissonClient.getLock(CacheKeys.lockOf(key));
        boolean locked = false;
        try {
            // 最多等 300ms，锁租期 10 秒
            locked = lock.tryLock(300, 10_000, TimeUnit.MILLISECONDS);
            if (locked) {
                // 双重检查，可能其他线程刚写完缓存
                cached = get(key, type);
                if (cached != null) return cached;

                T value = loader.get();
                if (value != null) {
                    set(key, value, jitter(ttl));
                }
                return value;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.warn("缓存互斥锁异常，降级查库，key={}", key, e);
            return loader.get();
        }
        finally {
            if (locked) {
                try {
                    if (lock.isHeldByCurrentThread()) {
                        lock.unlock();
                    }
                } catch (Exception e) {
                    log.warn("释放缓存互斥锁失败，key={}", key, e);
                }
            }
        }

        // 没抢到锁：短暂等待缓存，再兜底查库
        for (int i = 0; i < 3; i++) {
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
            cached = get(key, type);
            if (cached != null) return cached;
        }
        return loader.get();
    }
}
