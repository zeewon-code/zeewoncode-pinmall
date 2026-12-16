package com.zeewoncode.pinmall.task;

import com.zeewoncode.pinmall.cache.SeckillStockService;
import com.zeewoncode.pinmall.entity.SeckillSku;
import com.zeewoncode.pinmall.lock.LockExecutor;
import com.zeewoncode.pinmall.lock.LockKeys;
import com.zeewoncode.pinmall.mapper.SeckillSkuMapper;
import com.zeewoncode.pinmall.mapper.SkuMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 秒杀活动结束后，把未售出的预留库存归还给普通 SKU
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeckillStockReleaseTask {

    /** 秒杀商品数据访问 */
    private final SeckillSkuMapper seckillSkuMapper;
    /** 商品 SKU 数据访问 */
    private final SkuMapper skuMapper;
    /** 秒杀库存缓存服务 */
    private final SeckillStockService stockService;
    /** 分布式锁执行器 */
    private final LockExecutor lockExecutor;

    /**
     * 定时扫描已结束且仍有预留库存的秒杀 SKU，把未售出部分归还普通库存。
     * 通过分布式锁避免多实例重复执行。
     */
    @Scheduled(fixedDelay = 5 * 60_000L)
    public void releaseExpired() {
        lockExecutor.tryRun(
                LockKeys.task("seckill-stock-release"),
                0,
                5 * 60_000L,
                () -> {
                    for (SeckillSku seckillSku : seckillSkuMapper.selectReservedExpired()) {
                        release(seckillSku);
                    }
                });
    }

    /**
     * 归还单个秒杀 SKU 的剩余预留库存：剩余量加回普通 SKU、清零预留标记并清除缓存。
     * 单个失败只记录日志，下次任务会继续重试。
     *
     * @param seckillSku 已结束的秒杀 SKU
     */
    private void release(SeckillSku seckillSku) {
        Integer remaining = seckillSku.getAvailableStock();
        try {
            if (remaining != null && remaining > 0) {
                skuMapper.restoreStock(seckillSku.getSkuId(), remaining);
            }
            seckillSkuMapper.clearReserved(seckillSku.getId());
            stockService.evict(seckillSku.getId());
            log.info("秒杀活动结束归还预留库存: seckillSkuId={}, skuId={}, quantity={}",
                    seckillSku.getId(), seckillSku.getSkuId(), remaining);
        } catch (Exception e) {
            log.error("秒杀活动结束归还库存失败: seckillSkuId={}", seckillSku.getId(), e);
        }
    }
}
