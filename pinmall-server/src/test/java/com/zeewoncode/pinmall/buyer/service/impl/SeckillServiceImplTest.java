package com.zeewoncode.pinmall.buyer.service.impl;

import com.zeewoncode.pinmall.cache.SeckillKeys;
import com.zeewoncode.pinmall.cache.SeckillResultCache;
import com.zeewoncode.pinmall.cache.SeckillStockService;
import com.zeewoncode.pinmall.config.SeckillProperties;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.dto.SeckillOrderMessage;
import com.zeewoncode.pinmall.dto.SeckillRequestDTO;
import com.zeewoncode.pinmall.entity.SeckillActivity;
import com.zeewoncode.pinmall.entity.SeckillOrder;
import com.zeewoncode.pinmall.entity.SeckillSku;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.lock.LockExecutor;
import com.zeewoncode.pinmall.mapper.SeckillActivityMapper;
import com.zeewoncode.pinmall.mapper.SeckillOrderMapper;
import com.zeewoncode.pinmall.mapper.SeckillSkuMapper;
import com.zeewoncode.pinmall.mq.SeckillOrderProducer;
import com.zeewoncode.pinmall.support.SeckillOrderService;
import com.zeewoncode.pinmall.vo.SeckillResultVO;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.redisson.api.RRateLimiter;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.ObjectProvider;

import java.time.LocalDateTime;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SeckillServiceImplTest {

    private static final String REQUEST_ID = "req-1234567890abcdef";
    private static final Long USER_ID = 1001L;
    private static final Long OTHER_USER_ID = 2002L;
    private static final Long SECKILL_SKU_ID = 10L;
    private static final Long ACTIVITY_ID = 20L;

    @Mock
    private SeckillActivityMapper activityMapper;
    @Mock
    private SeckillSkuMapper seckillSkuMapper;
    @Mock
    private SeckillOrderMapper seckillOrderMapper;
    @Mock
    private SeckillStockService stockService;
    @Mock
    private SeckillOrderService orderService;
    @Mock
    private SeckillResultCache resultCache;
    @Mock
    private ObjectProvider<SeckillOrderProducer> producerProvider;
    @Mock
    private RedissonClient redissonClient;
    @Mock
    private RRateLimiter rateLimiter;
    @Mock
    private RRateLimiter globalLimiter;
    @Mock
    private SeckillOrderProducer producer;
    @Mock
    private LockExecutor lockExecutor;

    private final SeckillProperties properties = new SeckillProperties();
    private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
    private SeckillServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SeckillServiceImpl(activityMapper, seckillSkuMapper, seckillOrderMapper,
                stockService, orderService, resultCache, properties, producerProvider,
                redissonClient, meterRegistry, lockExecutor);
        lenient().when(lockExecutor.withLock(anyString(), anyLong(), anyLong(), any()))
                .thenAnswer(invocation -> ((Supplier<?>) invocation.getArgument(3)).get());
        lenient().when(redissonClient.getRateLimiter(anyString())).thenReturn(rateLimiter);
        lenient().when(rateLimiter.tryAcquire()).thenReturn(true);
    }

    @Test
    void sameRequestIdReturnsCachedResultWithoutConsumingStock() {
        SeckillResultVO cached = SeckillResultVO.builder()
                .requestId(REQUEST_ID)
                .userId(USER_ID)
                .status(SeckillResultVO.SUCCESS)
                .orderId(99L)
                .build();
        when(resultCache.get(REQUEST_ID)).thenReturn(cached);

        SeckillResultVO result = service.seckill(request(), USER_ID);

        assertThat(result).isSameAs(cached);
        verifyNoInteractions(lockExecutor, seckillSkuMapper, stockService, orderService);
        verify(resultCache, never()).save(any(SeckillResultVO.class));
    }

    @Test
    void sameRequestIdFromAnotherUserIsForbidden() {
        SeckillResultVO cached = SeckillResultVO.builder()
                .requestId(REQUEST_ID)
                .userId(USER_ID)
                .status(SeckillResultVO.SUCCESS)
                .orderId(99L)
                .build();
        when(resultCache.get(REQUEST_ID)).thenReturn(cached);

        BaseException ex = catchThrowableOfType(
                () -> service.seckill(request(), OTHER_USER_ID), BaseException.class);

        assertThat(ex.getCode()).isEqualTo(ErrorCode.FORBIDDEN.getCode());
        verifyNoInteractions(stockService, orderService);
    }

    @Test
    void existingDbRecordIsReturnedAndCachedWhenCacheMisses() {
        when(resultCache.get(REQUEST_ID)).thenReturn(null);
        when(seckillOrderMapper.selectByRequestId(REQUEST_ID)).thenReturn(
                SeckillOrder.builder()
                        .requestId(REQUEST_ID)
                        .userId(USER_ID)
                        .status(1)
                        .orderId(88L)
                        .build());

        SeckillResultVO result = service.seckill(request(), USER_ID);

        assertThat(result.getStatus()).isEqualTo(SeckillResultVO.SUCCESS);
        assertThat(result.getOrderId()).isEqualTo(88L);
        verify(resultCache).save(result);
        verifyNoInteractions(lockExecutor, seckillSkuMapper, stockService, orderService);
    }

    @Test
    void existingDbRecordFromAnotherUserIsForbidden() {
        when(resultCache.get(REQUEST_ID)).thenReturn(null);
        when(seckillOrderMapper.selectByRequestId(REQUEST_ID)).thenReturn(
                SeckillOrder.builder()
                        .requestId(REQUEST_ID)
                        .userId(USER_ID)
                        .status(1)
                        .orderId(88L)
                        .build());

        BaseException ex = catchThrowableOfType(
                () -> service.seckill(request(), OTHER_USER_ID), BaseException.class);

        assertThat(ex.getCode()).isEqualTo(ErrorCode.FORBIDDEN.getCode());
        verifyNoInteractions(stockService, orderService);
    }

    @Test
    void duplicateRequestReturnsResultWrittenWhileWaitingForLock() {
        SeckillResultVO queued = SeckillResultVO.builder()
                .requestId(REQUEST_ID)
                .userId(USER_ID)
                .status(SeckillResultVO.QUEUED)
                .build();
        // 锁外未命中，等待锁期间首个请求写入排队结果，锁内二次检查命中
        when(resultCache.get(REQUEST_ID)).thenReturn(null, queued);

        SeckillResultVO result = service.seckill(request(), USER_ID);

        assertThat(result).isSameAs(queued);
        verifyNoInteractions(seckillSkuMapper, stockService, orderService);
    }

    @Test
    void newRequestWithMqEnabledSavesQueuedThenSendsMessage() {
        properties.setMqEnabled(true);
        stubNewRequest();
        when(producerProvider.getIfAvailable()).thenReturn(producer);
        when(stockService.tryAcquire(SECKILL_SKU_ID, USER_ID)).thenReturn(3L);

        SeckillResultVO result = service.seckill(request(), USER_ID);

        assertThat(result.getStatus()).isEqualTo(SeckillResultVO.QUEUED);
        assertThat(result.getRequestId()).isEqualTo(REQUEST_ID);
        assertThat(result.getUserId()).isEqualTo(USER_ID);
        verify(stockService).warmUp(SECKILL_SKU_ID);
        InOrder order = inOrder(resultCache, producer);
        order.verify(resultCache).save(result);
        ArgumentCaptor<SeckillOrderMessage> captor =
                ArgumentCaptor.forClass(SeckillOrderMessage.class);
        order.verify(producer).send(captor.capture());
        assertThat(captor.getValue().getRequestId()).isEqualTo(REQUEST_ID);
        assertThat(captor.getValue().getUserId()).isEqualTo(USER_ID);
        assertThat(captor.getValue().getActivityId()).isEqualTo(ACTIVITY_ID);
        assertThat(captor.getValue().getSeckillSkuId()).isEqualTo(SECKILL_SKU_ID);
        verify(orderService, never()).handle(any(SeckillOrderMessage.class));
    }

    @Test
    void newRequestInSyncModeHandlesOrderDirectly() {
        properties.setMqEnabled(false);
        stubNewRequest();
        when(stockService.tryAcquire(SECKILL_SKU_ID, USER_ID)).thenReturn(0L);

        SeckillResultVO result = service.seckill(request(), USER_ID);

        assertThat(result.getStatus()).isEqualTo(SeckillResultVO.QUEUED);
        ArgumentCaptor<SeckillOrderMessage> captor =
                ArgumentCaptor.forClass(SeckillOrderMessage.class);
        verify(orderService).handle(captor.capture());
        assertThat(captor.getValue().getRequestId()).isEqualTo(REQUEST_ID);
        verify(resultCache, never()).save(any(SeckillResultVO.class));
        verifyNoInteractions(producer);
    }

    @Test
    void mqSendFailureRollsBackStockAndDeletesQueuedResult() {
        properties.setMqEnabled(true);
        stubNewRequest();
        when(producerProvider.getIfAvailable()).thenReturn(producer);
        when(stockService.tryAcquire(SECKILL_SKU_ID, USER_ID)).thenReturn(1L);
        doThrow(new RuntimeException("broker down"))
                .when(producer).send(any(SeckillOrderMessage.class));

        BaseException ex = catchThrowableOfType(
                () -> service.seckill(request(), USER_ID), BaseException.class);

        assertThat(ex.getCode()).isEqualTo(ErrorCode.SECKILL_SYSTEM_ERROR.getCode());
        verify(stockService).rollback(SECKILL_SKU_ID, USER_ID);
        verify(resultCache).delete(REQUEST_ID);
        verify(orderService, never()).handle(any(SeckillOrderMessage.class));
    }

    @Test
    void soldOutRejectedWithoutConsumingQueue() {
        stubNewRequest();
        when(stockService.tryAcquire(SECKILL_SKU_ID, USER_ID)).thenReturn(-1L);

        BaseException ex = catchThrowableOfType(
                () -> service.seckill(request(), USER_ID), BaseException.class);

        assertThat(ex.getCode()).isEqualTo(ErrorCode.SECKILL_SOLD_OUT.getCode());
        verify(stockService, never()).rollback(anyLong(), anyLong());
        verify(resultCache, never()).save(any(SeckillResultVO.class));
        verifyNoInteractions(orderService, producerProvider);
    }

    @Test
    void alreadyClaimedRejected() {
        stubNewRequest();
        when(stockService.tryAcquire(SECKILL_SKU_ID, USER_ID)).thenReturn(-2L);

        BaseException ex = catchThrowableOfType(
                () -> service.seckill(request(), USER_ID), BaseException.class);

        assertThat(ex.getCode()).isEqualTo(ErrorCode.SECKILL_ALREADY_CLAIMED.getCode());
        verify(stockService, never()).rollback(anyLong(), anyLong());
        verifyNoInteractions(orderService, producerProvider);
    }

    @Test
    void rateLimitedRejectedBeforeRedisDeduction() {
        stubNewRequest();
        when(rateLimiter.tryAcquire()).thenReturn(false);

        BaseException ex = catchThrowableOfType(
                () -> service.seckill(request(), USER_ID), BaseException.class);

        assertThat(ex.getCode()).isEqualTo(ErrorCode.OPERATION_TOO_FREQUENT.getCode());
        verify(stockService, never()).warmUp(anyLong());
        verify(stockService, never()).tryAcquire(anyLong(), anyLong());
    }

    @Test
    void globalRateLimitRejectedBeforeUserLimiter() {
        stubNewRequest();
        when(redissonClient.getRateLimiter(SeckillKeys.globalRate())).thenReturn(globalLimiter);
        when(globalLimiter.tryAcquire()).thenReturn(false);

        BaseException ex = catchThrowableOfType(
                () -> service.seckill(request(), USER_ID), BaseException.class);

        assertThat(ex.getCode()).isEqualTo(ErrorCode.OPERATION_TOO_FREQUENT.getCode());
        verify(redissonClient, never()).getRateLimiter(SeckillKeys.rate(USER_ID));
        verify(stockService, never()).warmUp(anyLong());
        verify(stockService, never()).tryAcquire(anyLong(), anyLong());
        verifyNoInteractions(orderService, producerProvider);
    }

    @Test
    void rateLimiterRedisFailureReturnsSystemError() {
        stubNewRequest();
        when(rateLimiter.tryAcquire()).thenThrow(new RuntimeException("redis down"));

        BaseException ex = catchThrowableOfType(
                () -> service.seckill(request(), USER_ID), BaseException.class);

        assertThat(ex.getCode()).isEqualTo(ErrorCode.SECKILL_SYSTEM_ERROR.getCode());
        verify(stockService, never()).warmUp(anyLong());
        verify(stockService, never()).tryAcquire(anyLong(), anyLong());
        verifyNoInteractions(orderService, producerProvider);
        assertThat(meterRegistry.get("pinmall.seckill.requests")
                .tag("result", "system_error").counter().count()).isEqualTo(1.0);
    }

    @Test
    void stockRedisFailureReturnsSystemErrorWithoutRollback() {
        stubNewRequest();
        when(stockService.tryAcquire(SECKILL_SKU_ID, USER_ID))
                .thenThrow(new RuntimeException("redis down"));

        BaseException ex = catchThrowableOfType(
                () -> service.seckill(request(), USER_ID), BaseException.class);

        assertThat(ex.getCode()).isEqualTo(ErrorCode.SECKILL_SYSTEM_ERROR.getCode());
        // 预扣结果未知时不回滚，避免未扣减时误增库存
        verify(stockService, never()).rollback(anyLong(), anyLong());
        verify(resultCache, never()).save(any(SeckillResultVO.class));
        verifyNoInteractions(orderService, producerProvider);
        assertThat(meterRegistry.get("pinmall.seckill.requests")
                .tag("result", "system_error").counter().count()).isEqualTo(1.0);
    }

    @Test
    void notStartedActivityRejected() {
        properties.setMqEnabled(false);
        when(resultCache.get(REQUEST_ID)).thenReturn(null);
        when(seckillSkuMapper.selectById(SECKILL_SKU_ID)).thenReturn(seckillSku());
        SeckillActivity activity = activity();
        activity.setStartTime(LocalDateTime.now().plusMinutes(5));
        when(activityMapper.selectVisibleById(ACTIVITY_ID)).thenReturn(activity);

        BaseException ex = catchThrowableOfType(
                () -> service.seckill(request(), USER_ID), BaseException.class);

        assertThat(ex.getCode()).isEqualTo(ErrorCode.SECKILL_NOT_STARTED.getCode());
        verifyNoInteractions(redissonClient, stockService, orderService);
    }

    @Test
    void getResultThrowsWhenNeitherCacheNorDbHasRecord() {
        when(resultCache.get(REQUEST_ID)).thenReturn(null);
        when(seckillOrderMapper.selectByRequestId(REQUEST_ID)).thenReturn(null);

        BaseException ex = catchThrowableOfType(
                () -> service.getResult(REQUEST_ID, USER_ID), BaseException.class);

        assertThat(ex.getCode()).isEqualTo(ErrorCode.SECKILL_RESULT_NOT_FOUND.getCode());
    }

    @Test
    void getResultMapsStoredFailureRecord() {
        when(resultCache.get(REQUEST_ID)).thenReturn(null);
        when(seckillOrderMapper.selectByRequestId(REQUEST_ID)).thenReturn(
                SeckillOrder.builder()
                        .requestId(REQUEST_ID)
                        .userId(USER_ID)
                        .status(2)
                        .failReason("库存不足")
                        .build());

        SeckillResultVO result = service.getResult(REQUEST_ID, USER_ID);

        assertThat(result.getStatus()).isEqualTo(SeckillResultVO.FAILED);
        assertThat(result.getFailReason()).isEqualTo("库存不足");
        verify(resultCache).save(result);
    }

    private void stubNewRequest() {
        when(resultCache.get(REQUEST_ID)).thenReturn(null);
        when(seckillSkuMapper.selectById(SECKILL_SKU_ID)).thenReturn(seckillSku());
        when(activityMapper.selectVisibleById(ACTIVITY_ID)).thenReturn(activity());
    }

    private SeckillRequestDTO request() {
        SeckillRequestDTO dto = new SeckillRequestDTO();
        dto.setSeckillSkuId(SECKILL_SKU_ID);
        dto.setRequestId(REQUEST_ID);
        return dto;
    }

    private SeckillSku seckillSku() {
        return SeckillSku.builder()
                .id(SECKILL_SKU_ID)
                .activityId(ACTIVITY_ID)
                .skuId(1L)
                .build();
    }

    private SeckillActivity activity() {
        return SeckillActivity.builder()
                .id(ACTIVITY_ID)
                .merchantId(1L)
                .status(1)
                .startTime(LocalDateTime.now().minusHours(1))
                .endTime(LocalDateTime.now().plusHours(1))
                .build();
    }
}
