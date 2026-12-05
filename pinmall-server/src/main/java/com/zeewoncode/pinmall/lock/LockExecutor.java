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

@Slf4j
@Component
@RequiredArgsConstructor
public class LockExecutor {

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