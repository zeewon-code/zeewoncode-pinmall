package com.zeewoncode.pinmall.mq;

import com.rabbitmq.client.Channel;
import com.zeewoncode.pinmall.config.SeckillRabbitConfig;
import com.zeewoncode.pinmall.config.TraceIdFilter;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.dto.SeckillOrderMessage;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.exception.SeckillSoldOutException;
import com.zeewoncode.pinmall.support.SeckillCompensationService;
import com.zeewoncode.pinmall.support.SeckillOrderService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.amqp.AmqpException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SeckillOrderConsumerTest {

    private static final String REQUEST_ID = "req-1234567890abcdef";
    private static final Long USER_ID = 1001L;
    private static final Long ACTIVITY_ID = 20L;
    private static final Long SECKILL_SKU_ID = 10L;
    private static final long DELIVERY_TAG = 7L;

    @Mock
    private SeckillOrderService orderService;
    @Mock
    private SeckillCompensationService compensationService;
    @Mock
    private SeckillOrderProducer producer;
    @Mock
    private Channel channel;

    private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
    private SeckillOrderConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new SeckillOrderConsumer(orderService, compensationService, producer, meterRegistry);
    }

    @Test
    void successMarksSuccessAndAcks() throws Exception {
        SeckillOrderMessage message = message();
        when(orderService.handle(message)).thenReturn(500L);

        consumer.onMessage(message, channel, DELIVERY_TAG, null);

        verify(compensationService).markSuccess(message, 500L);
        verify(compensationService, never()).markFailed(any(), anyString());
        verify(channel).basicAck(DELIVERY_TAG, false);
        verify(channel, never()).basicNack(DELIVERY_TAG, false, false);
        verifyNoInteractions(producer);
        assertThat(MDC.get(TraceIdFilter.TRACE_ID)).isNull();
    }

    @Test
    void duplicateMessageForAlreadySucceededRequestReusesOrderAndAcks() throws Exception {
        // 消费重投时落库服务按 requestId 返回原订单，补偿服务幂等写入成功结果
        SeckillOrderMessage message = message();
        when(orderService.handle(message)).thenReturn(500L);

        consumer.onMessage(message, channel, DELIVERY_TAG, 2);

        verify(compensationService).markSuccess(message, 500L);
        verify(channel).basicAck(DELIVERY_TAG, false);
        verifyNoInteractions(producer);
    }

    @Test
    void soldOutMarksFailedAndAcks() throws Exception {
        SeckillOrderMessage message = message();
        when(orderService.handle(message))
                .thenThrow(new SeckillSoldOutException(REQUEST_ID));

        consumer.onMessage(message, channel, DELIVERY_TAG, null);

        verify(compensationService).markFailed(message, "库存不足");
        verify(compensationService, never()).markSuccess(any(), any());
        verify(channel).basicAck(DELIVERY_TAG, false);
        verifyNoInteractions(producer);
        assertThat(MDC.get(TraceIdFilter.TRACE_ID)).isNull();
    }

    @Test
    void businessErrorMarksFailedWithMessageAndAcks() throws Exception {
        SeckillOrderMessage message = message();
        BaseException error = new BaseException(ErrorCode.SECKILL_ALREADY_CLAIMED);
        when(orderService.handle(message)).thenThrow(error);

        consumer.onMessage(message, channel, DELIVERY_TAG, null);

        verify(compensationService).markFailed(message, error.getMessage());
        verify(channel).basicAck(DELIVERY_TAG, false);
        verifyNoInteractions(producer);
        assertThat(MDC.get(TraceIdFilter.TRACE_ID)).isNull();
    }

    @Test
    void unknownErrorRepublishesToRetryQueueAndAcks() throws Exception {
        SeckillOrderMessage message = message();
        when(orderService.handle(message)).thenThrow(new RuntimeException("db down"));

        consumer.onMessage(message, channel, DELIVERY_TAG, null);

        verify(producer).sendToRetry(message, 1);
        verify(compensationService, never()).markFailed(any(), anyString());
        verify(channel).basicAck(DELIVERY_TAG, false);
        verify(channel, never()).basicNack(DELIVERY_TAG, false, false);
        assertThat(meterRegistry.get("pinmall.seckill.retry")
                .tag("result", "requeued").counter().count()).isEqualTo(1.0);
        assertThat(MDC.get(TraceIdFilter.TRACE_ID)).isNull();
    }

    @Test
    void unknownErrorWithExistingRetryCountUsesNextRetryQueue() throws Exception {
        SeckillOrderMessage message = message();
        when(orderService.handle(message)).thenThrow(new RuntimeException("db down"));

        consumer.onMessage(message, channel, DELIVERY_TAG, 2);

        verify(producer).sendToRetry(message, 3);
        verify(compensationService, never()).markFailed(any(), anyString());
        verify(channel).basicAck(DELIVERY_TAG, false);
    }

    @Test
    void unknownErrorWhenRetriesExhaustedCompensatesAndNacks() throws Exception {
        SeckillOrderMessage message = message();
        when(orderService.handle(message)).thenThrow(new RuntimeException("db down"));

        consumer.onMessage(message, channel, DELIVERY_TAG, SeckillRabbitConfig.MAX_RETRIES);

        verifyNoInteractions(producer);
        verify(compensationService).markFailed(message, "系统异常");
        verify(channel).basicNack(DELIVERY_TAG, false, false);
        verify(channel, never()).basicAck(DELIVERY_TAG, false);
        assertThat(meterRegistry.get("pinmall.seckill.retry")
                .tag("result", "exhausted").counter().count()).isEqualTo(1.0);
        assertThat(MDC.get(TraceIdFilter.TRACE_ID)).isNull();
    }

    @Test
    void retryPublishFailureFallsBackToCompensation() throws Exception {
        SeckillOrderMessage message = message();
        when(orderService.handle(message)).thenThrow(new RuntimeException("db down"));
        doThrow(new AmqpException("broker unavailable"))
                .when(producer).sendToRetry(message, 1);

        consumer.onMessage(message, channel, DELIVERY_TAG, null);

        verify(compensationService).markFailed(message, "系统异常");
        verify(channel).basicNack(DELIVERY_TAG, false, false);
        verify(channel, never()).basicAck(DELIVERY_TAG, false);
        assertThat(meterRegistry.get("pinmall.seckill.retry")
                .tag("result", "publish_failed").counter().count()).isEqualTo(1.0);
        assertThat(MDC.get(TraceIdFilter.TRACE_ID)).isNull();
    }

    @Test
    void compensationFailureStillNacksAndClearsMdc() throws Exception {
        SeckillOrderMessage message = message();
        when(orderService.handle(message)).thenThrow(new RuntimeException("db down"));
        doThrow(new RuntimeException("compensate failed"))
                .when(compensationService).markFailed(message, "系统异常");

        consumer.onMessage(message, channel, DELIVERY_TAG, SeckillRabbitConfig.MAX_RETRIES);

        verify(channel).basicNack(DELIVERY_TAG, false, false);
        assertThat(MDC.get(TraceIdFilter.TRACE_ID)).isNull();
    }

    private SeckillOrderMessage message() {
        return SeckillOrderMessage.builder()
                .requestId(REQUEST_ID)
                .userId(USER_ID)
                .activityId(ACTIVITY_ID)
                .seckillSkuId(SECKILL_SKU_ID)
                .timestamp(1797435000000L)
                .build();
    }
}
