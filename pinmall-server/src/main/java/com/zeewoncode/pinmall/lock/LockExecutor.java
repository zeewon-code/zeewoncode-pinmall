package com.zeewoncode.pinmall.lock;

import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.exception.BaseException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 基于 Redisson 的分布式锁执行器，提供互斥执行与任务跳过两种语义
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LockExecutor {

    /** Redisson 客户端 */
    private final RedissonClient redissonClient;

    /** 业务锁：抢不到锁直接抛异常 */
    public <T> T withLock(String key, long waitMs, long leaseMs, Supplier<T> action) {
        RLock lock = redissonClient.getLock(key);
        boolean locked;
        try {
            locked = lock.tryLock(waitMs, leaseMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BaseException(ErrorCode.OPERATION_TOO_FREQUENT);
        } catch (Exception e) {
            log.warn("获取分布式锁失败, key={}", key, e);
            throw new BaseException(ErrorCode.OPERATION_TOO_FREQUENT);
        }
        if (!locked) {
            throw new BaseException(ErrorCode.OPERATION_TOO_FREQUENT);
        }
        try {
            return action.get();
        } finally {
            unlockSafely(lock, key);
        }
    }

    /** 任务锁：抢不到锁直接跳过 */
    public boolean tryRun(String key, long waitMs, long leaseMs, Runnable action) {
        RLock lock = redissonClient.getLock(key);
        boolean locked;
        try {
            locked = lock.tryLock(waitMs, leaseMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception e) {
            log.warn("获取任务锁失败, key={}", key, e);
            return false;
        }
        if (!locked) {
            return false;
        }
        try {
            action.run();
            return true;
        } finally {
            unlockSafely(lock, key);
        }
    }

    /**
     * 安全释放锁：仅当锁由当前线程持有时才解锁，避免误删他人锁
     *
     * @param lock 分布式锁
     * @param key  锁 key，仅用于日志
     */
    private void unlockSafely(RLock lock, String key) {
        try {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        } catch (Exception e) {
            log.warn("释放锁失败, key={}", key, e);
        }
    }
}