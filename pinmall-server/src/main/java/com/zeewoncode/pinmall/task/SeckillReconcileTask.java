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
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 秒杀库存对账与处理中记录补偿
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeckillReconcileTask {

    /** 秒杀商品数据访问 */
    private final SeckillSkuMapper seckillSkuMapper;
    /** 秒杀订单数据访问 */
    private final SeckillOrderMapper seckillOrderMapper;
    /** 秒杀库存缓存服务 */
    private final SeckillStockService stockService;
    /** 秒杀失败补偿服务 */
    private final SeckillCompensationService compensationService;
    /** 分布式锁执行器 */
    private final LockExecutor lockExecutor;
    /** 指标注册表，用于暴露库存对账不一致数量 */
    private final MeterRegistry meterRegistry;
    /** 最近一次对账发现不一致的秒杀 SKU 数量 */
    private final AtomicInteger stockMismatchCount = new AtomicInteger();

    /**
     * 注册库存对账不一致指标，供 Prometheus 告警与看板使用
     */
    @PostConstruct
    void initMetrics() {
        Gauge.builder("pinmall.seckill.stock.mismatch", stockMismatchCount, AtomicInteger::get)
                .description("最近一次对账发现 Redis 与数据库不一致的秒杀 SKU 数量")
                .register(meterRegistry);
    }

    /**
     * 定时执行秒杀对账：先核对 Redis 与数据库库存，再补偿长时间停留在「处理中」的秒杀单。
     * 通过分布式锁避免多实例重复执行。
     */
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

    /**
     * 核对进行中秒杀 SKU 的缓存库存。
     * 以「总库存 - 成功订单数」作为期望值，与 Redis 中剩余库存比对，不一致时仅记录错误日志并更新指标供人工介入。
     */
    private void reconcileStock() {
        List<SeckillSku> skus = seckillSkuMapper.selectOngoing();
        int mismatch = 0;
        for (SeckillSku sku : skus) {
            int sold = seckillOrderMapper.countSuccess(sku.getId());
            int expected = sku.getTotalStock() - sold;
            int redisStock = stockService.getStock(sku.getId());
            if (redisStock != expected) {
                mismatch++;
                log.error("秒杀库存不一致, seckillSkuId={}, redis={}, expected={}",
                        sku.getId(), redisStock, expected);
            }
        }
        stockMismatchCount.set(mismatch);
    }

    /**
     * 把超过 10 分钟仍处于「处理中」的秒杀单判定为失败并触发补偿。
     * 补偿会写失败结果、回滚秒杀库存与购买资格，保证用户不会一直卡在排队状态。
     */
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
