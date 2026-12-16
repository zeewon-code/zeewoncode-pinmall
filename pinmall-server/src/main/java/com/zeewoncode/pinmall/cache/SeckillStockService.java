package com.zeewoncode.pinmall.cache;

import com.zeewoncode.pinmall.entity.SeckillActivity;
import com.zeewoncode.pinmall.entity.SeckillSku;
import com.zeewoncode.pinmall.mapper.SeckillActivityMapper;
import com.zeewoncode.pinmall.mapper.SeckillSkuMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 秒杀库存：预热、预扣、回滚、回补
 */
@Slf4j
@Service
public class SeckillStockService {

    /** Redis 模板 */
    private final StringRedisTemplate redisTemplate;
    /** 秒杀商品数据访问 */
    private final SeckillSkuMapper seckillSkuMapper;
    /** 秒杀活动数据访问 */
    private final SeckillActivityMapper activityMapper;
    /** 预扣库存 Lua 脚本 */
    private final DefaultRedisScript<Long> deductScript;
    /** 回滚库存 Lua 脚本 */
    private final DefaultRedisScript<Long> rollbackScript;

    /**
     * 构造秒杀库存服务
     *
     * @param redisTemplate    Redis 操作模板
     * @param seckillSkuMapper 秒杀商品 Mapper，用于回源库存
     * @param activityMapper   秒杀活动 Mapper，用于计算缓存 TTL
     * @param deductScript     预扣库存 Lua 脚本（原子判重 + 扣减）
     * @param rollbackScript   回滚库存 Lua 脚本
     */
    public SeckillStockService(StringRedisTemplate redisTemplate,
                               SeckillSkuMapper seckillSkuMapper,
                               SeckillActivityMapper activityMapper,
                               @Qualifier("seckillDeductScript") DefaultRedisScript<Long> deductScript,
                               @Qualifier("seckillRollbackScript") DefaultRedisScript<Long> rollbackScript) {
        this.redisTemplate = redisTemplate;
        this.seckillSkuMapper = seckillSkuMapper;
        this.activityMapper = activityMapper;
        this.deductScript = deductScript;
        this.rollbackScript = rollbackScript;
    }

    /**
     * 活动开始前/首次访问时预热
     */
    public void warmUp(Long seckillSkuId) {
        SeckillSku sku = seckillSkuMapper.selectById(seckillSkuId);
        if (sku == null) {
            return;
        }
        SeckillActivity activity = activityMapper.selectById(sku.getActivityId());
        Duration ttl = ttlOf(activity);
        String stockKey = SeckillKeys.stock(seckillSkuId);
        String usersKey = SeckillKeys.users(seckillSkuId);
        try {
            redisTemplate.opsForValue().setIfAbsent(
                    stockKey, String.valueOf(sku.getAvailableStock()), ttl);
            redisTemplate.expire(usersKey, ttl);
        } catch (Exception e) {
            log.warn("秒杀库存预热失败, seckillSkuId={}", seckillSkuId, e);
        }
    }

    /**
     * 清理秒杀库存与购买资格缓存（编辑活动重建秒杀商品时使用）
     */
    public void evict(Long seckillSkuId) {
        try {
            redisTemplate.delete(List.of(
                    SeckillKeys.stock(seckillSkuId),
                    SeckillKeys.users(seckillSkuId)));
        } catch (Exception e) {
            log.warn("清理秒杀库存缓存失败, seckillSkuId={}", seckillSkuId, e);
        }
    }

    /**
     * 读取剩余库存，Redis 未命中时回源数据库并预热
     */
    public int getStock(Long seckillSkuId) {
        String key = SeckillKeys.stock(seckillSkuId);
        try {
            String value = redisTemplate.opsForValue().get(key);
            if (value != null) {
                return Integer.parseInt(value);
            }
        } catch (Exception e) {
            log.warn("读取秒杀库存失败, seckillSkuId={}", seckillSkuId, e);
        }
        SeckillSku sku = seckillSkuMapper.selectById(seckillSkuId);
        if (sku == null) {
            return 0;
        }
        warmUp(seckillSkuId);
        return sku.getAvailableStock();
    }

    /**
     * Lua 原子预扣
     *
     * @return >=0 成功，-1 售罄，-2 已抢过
     */
    public long tryAcquire(Long seckillSkuId, Long userId) {
        Long result = redisTemplate.execute(
                deductScript,
                List.of(SeckillKeys.stock(seckillSkuId),
                        SeckillKeys.users(seckillSkuId)),
                String.valueOf(userId));
        return result == null ? -1 : result;
    }

    /**
     * 回滚一次预扣：库存 +1，移除用户标记
     */
    public void rollback(Long seckillSkuId, Long userId) {
        try {
            redisTemplate.execute(
                    rollbackScript,
                    List.of(SeckillKeys.stock(seckillSkuId),
                            SeckillKeys.users(seckillSkuId)),
                    String.valueOf(userId));
        } catch (Exception e) {
            log.error("秒杀库存回滚失败, seckillSkuId={}, userId={}",
                    seckillSkuId, userId, e);
        }
    }

    /**
     * 事务提交后回滚一次预扣
     */
    public void rollbackAfterCommit(Long seckillSkuId, Long userId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        /**
                         * 事务提交后回滚预扣，保证数据库操作已落地
                         */
                        @Override
                        public void afterCommit() {
                            rollback(seckillSkuId, userId);
                        }
                    });
        } else {
            rollback(seckillSkuId, userId);
        }
    }

    /**
     * 取消/退款后回补库存并释放用户购买资格，事务提交后执行
     */
    public void restoreAfterCommit(Long seckillSkuId, Long userId) {
        Runnable action = () -> {
            increment(seckillSkuId);
            releaseUser(seckillSkuId, userId);
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        /**
                         * 事务提交后执行库存回补与资格释放
                         */
                        @Override
                        public void afterCommit() {
                            action.run();
                        }
                    });
        } else {
            action.run();
        }
    }

    /**
     * 库存 +1；key 不存在（已过期）时重新预热，避免脏增量
     *
     * @param seckillSkuId 秒杀商品 ID
     */
    public void increment(Long seckillSkuId) {
        String key = SeckillKeys.stock(seckillSkuId);
        try {
            if (Boolean.TRUE.equals(redisTemplate.hasKey(key))) {
                redisTemplate.opsForValue().increment(key);
            } else {
                warmUp(seckillSkuId);
            }
        } catch (Exception e) {
            log.warn("秒杀库存回补失败, seckillSkuId={}", seckillSkuId, e);
        }
    }

    /**
     * 释放用户的秒杀购买资格，允许取消/退款后再次抢购
     */
    private void releaseUser(Long seckillSkuId, Long userId) {
        try {
            redisTemplate.opsForSet().remove(
                    SeckillKeys.users(seckillSkuId), String.valueOf(userId));
        } catch (Exception e) {
            log.warn("释放秒杀购买资格失败, seckillSkuId={}, userId={}",
                    seckillSkuId, userId, e);
        }
    }

    /**
     * 计算秒杀缓存 TTL：活动结束时间 + 1 天，活动缺失或已结束则默认 1 天
     *
     * @param activity 秒杀活动，可为 null
     * @return 缓存有效期
     */
    private Duration ttlOf(SeckillActivity activity) {
        if (activity == null || activity.getEndTime() == null) {
            return Duration.ofDays(1);
        }
        Duration ttl = Duration.between(LocalDateTime.now(), activity.getEndTime())
                .plusDays(1);
        return ttl.isNegative() ? Duration.ofDays(1) : ttl;
    }
}
