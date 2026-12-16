package com.zeewoncode.pinmall.mq;

import com.zeewoncode.pinmall.config.SeckillRabbitConfig;
import com.zeewoncode.pinmall.dto.SeckillOrderMessage;
import com.zeewoncode.pinmall.support.SeckillCompensationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class SeckillOrderProducerTest {

    private static final String REQUEST_ID = "req-1234567890abcdef";
    private static final Long USER_ID = 1001L;
    private static final Long ACTIVITY_ID = 20L;
    private static final Long SECKILL_SKU_ID = 10L;

    @Mock
    private RabbitTemplate rabbitTemplate;
    @Mock
    private SeckillCompensationService compensationService;

    private SeckillOrderProducer producer;

    @BeforeEach
    void setUp() {
        producer = new SeckillOrderProducer(rabbitTemplate, compensationService);
    }

    @Test
    void sendToRetryUsesRetryRoutingKeyHeaderAndWaitsForAck() {
        SeckillOrderMessage message = message();
        AtomicReference<Message> processed = new AtomicReference<>();
        doAnswer(invocation -> {
            MessagePostProcessor processor = invocation.getArgument(3);
            CorrelationData correlationData = invocation.getArgument(4);
            Message raw = new Message(new byte[0], new MessageProperties());
            processed.set(processor.postProcessMessage(raw));
            correlationData.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).convertAndSend(
                eq(SeckillRabbitConfig.EXCHANGE),
                eq(SeckillRabbitConfig.retryRoutingKey(2)),
                eq(message),
                any(MessagePostProcessor.class),
                any(CorrelationData.class));

        producer.sendToRetry(message, 2);

        Object retryHeader = processed.get().getMessageProperties()
                .getHeader(SeckillRabbitConfig.RETRY_COUNT_HEADER);
        assertThat(retryHeader).isEqualTo(2);
        verifyNoInteractions(compensationService);
    }

    @Test
    void sendToRetryThrowsWhenBrokerRejects() {
        SeckillOrderMessage message = message();
        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(4);
            correlationData.getFuture().complete(new CorrelationData.Confirm(false, "nack"));
            return null;
        }).when(rabbitTemplate).convertAndSend(
                eq(SeckillRabbitConfig.EXCHANGE),
                eq(SeckillRabbitConfig.retryRoutingKey(1)),
                eq(message),
                any(MessagePostProcessor.class),
                any(CorrelationData.class));

        assertThatThrownBy(() -> producer.sendToRetry(message, 1))
                .isInstanceOf(AmqpException.class);
        verifyNoInteractions(compensationService);
    }

    @Test
    void sendToRetryThrowsWhenPublishFails() {
        SeckillOrderMessage message = message();
        doThrow(new AmqpException("broker down")).when(rabbitTemplate).convertAndSend(
                eq(SeckillRabbitConfig.EXCHANGE),
                eq(SeckillRabbitConfig.retryRoutingKey(1)),
                eq(message),
                any(MessagePostProcessor.class),
                any(CorrelationData.class));

        assertThatThrownBy(() -> producer.sendToRetry(message, 1))
                .isInstanceOf(AmqpException.class);
        verifyNoInteractions(compensationService);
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
