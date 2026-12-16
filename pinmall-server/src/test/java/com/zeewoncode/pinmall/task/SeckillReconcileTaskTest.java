package com.zeewoncode.pinmall.task;

import com.zeewoncode.pinmall.cache.SeckillStockService;
import com.zeewoncode.pinmall.entity.SeckillSku;
import com.zeewoncode.pinmall.lock.LockExecutor;
import com.zeewoncode.pinmall.mapper.SeckillOrderMapper;
import com.zeewoncode.pinmall.mapper.SeckillSkuMapper;
import com.zeewoncode.pinmall.support.SeckillCompensationService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SeckillReconcileTaskTest {

    private static final Long SECKILL_SKU_ID = 10L;

    @Mock
    private SeckillSkuMapper seckillSkuMapper;
    @Mock
    private SeckillOrderMapper seckillOrderMapper;
    @Mock
    private SeckillStockService stockService;
    @Mock
    private SeckillCompensationService compensationService;
    @Mock
    private LockExecutor lockExecutor;

    private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
    private SeckillReconcileTask task;

    @BeforeEach
    void setUp() {
        task = new SeckillReconcileTask(seckillSkuMapper, seckillOrderMapper,
                stockService, compensationService, lockExecutor, meterRegistry);
        task.initMetrics();
        when(lockExecutor.tryRun(anyString(), anyLong(), anyLong(), any()))
                .thenAnswer(invocation -> {
                    ((Runnable) invocation.getArgument(3)).run();
                    return true;
                });
        when(seckillOrderMapper.selectStaleProcessing(any(LocalDateTime.class)))
                .thenReturn(List.of());
    }

    @Test
    void reconcileRecordsMismatchCountAsGauge() {
        when(seckillSkuMapper.selectOngoing()).thenReturn(List.of(
                sku(10L, 10), sku(11L, 5)));
        when(seckillOrderMapper.countSuccess(10L)).thenReturn(4);
        when(stockService.getStock(10L)).thenReturn(5);
        when(seckillOrderMapper.countSuccess(11L)).thenReturn(1);
        when(stockService.getStock(11L)).thenReturn(4);

        task.reconcile();

        assertThat(meterRegistry.get("pinmall.seckill.stock.mismatch").gauge().value())
                .isEqualTo(1.0);
    }

    @Test
    void reconcileResetsGaugeWhenStockMatches() {
        when(seckillSkuMapper.selectOngoing()).thenReturn(List.of(sku(10L, 10)));
        when(seckillOrderMapper.countSuccess(10L)).thenReturn(4);
        when(stockService.getStock(10L)).thenReturn(6);

        task.reconcile();

        assertThat(meterRegistry.get("pinmall.seckill.stock.mismatch").gauge().value())
                .isEqualTo(0.0);
    }

    private SeckillSku sku(Long id, int totalStock) {
        return SeckillSku.builder()
                .id(id)
                .totalStock(totalStock)
                .build();
    }
}
