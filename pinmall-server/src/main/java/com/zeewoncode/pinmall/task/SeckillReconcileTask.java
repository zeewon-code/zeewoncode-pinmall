package com.zeewoncode.pinmall.task;

import com.zeewoncode.pinmall.cache.SeckillStockService;
import com.zeewoncode.pinmall.dto.SeckillOrderMessage;
import com.zeewoncode.pinmall.entity.SeckillOrder;
import com.zeewoncode.pinmall.entity.SeckillSku;
import com.zeewoncode.pinmall.lock.LockExecutor;
import com.zeewoncode.pinmall.lock.LockKeys;
import com.zeewoncode.pinmall.mapper.SeckillOrderMapper;
import com.zeewoncode.pinmall.mapper.SeckillSkuMapper;
import com.zeewoncode.pinmall.support.SeckillCompensationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 秒杀库存对账与处理中记录补偿
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeckillReconcileTask {

    private final SeckillSkuMapper seckillSkuMapper;
    private final SeckillOrderMapper seckillOrderMapper;
    private final SeckillStockService stockService;
    private final SeckillCompensationService compensationService;
    private final LockExecutor lockExecutor;

    @Scheduled(fixedDelay = 5 * 60_000L)
    public void reconcile() {
        lockExecutor.tryRun(
                LockKeys.task("seckill-reconcile"),
                0,
                10 * 60_000L,
                () -> {
                    reconcileStock();
                    markStaleProcessing();
                });
    }

    private void reconcileStock() {
        List<SeckillSku> skus = seckillSkuMapper.selectOngoing();
        for (SeckillSku sku : skus) {
            int sold = seckillOrderMapper.countSuccess(sku.getId());
            int expected = sku.getTotalStock() - sold;
            int redisStock = stockService.getStock(sku.getId());
            if (redisStock != expected) {
                log.error("秒杀库存不一致, seckillSkuId={}, redis={}, expected={}",
                        sku.getId(), redisStock, expected);
            }
        }
    }

    private void markStaleProcessing() {
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(10);
        for (SeckillOrder order : seckillOrderMapper.selectStaleProcessing(deadline)) {
            try {
                compensationService.markFailed(
                        SeckillOrderMessage.builder()
                                .requestId(order.getRequestId())
                                .userId(order.getUserId())
                                .activityId(order.getActivityId())
                                .seckillSkuId(order.getSeckillSkuId())
                                .build(),
                        "处理超时");
            } catch (Exception e) {
                log.error("秒杀处理中超时补偿失败, requestId={}",
                        order.getRequestId(), e);
            }
        }
    }
}
