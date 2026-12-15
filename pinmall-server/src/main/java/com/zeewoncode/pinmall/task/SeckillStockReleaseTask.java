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

    private final SeckillSkuMapper seckillSkuMapper;
    private final SkuMapper skuMapper;
    private final SeckillStockService stockService;
    private final LockExecutor lockExecutor;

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
