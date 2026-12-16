package com.zeewoncode.pinmall.mq;

import com.rabbitmq.client.Channel;
import com.zeewoncode.pinmall.config.SeckillRabbitConfig;
import com.zeewoncode.pinmall.config.TraceIdFilter;
import com.zeewoncode.pinmall.dto.SeckillOrderMessage;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.exception.SeckillSoldOutException;
import com.zeewoncode.pinmall.support.SeckillCompensationService;
import com.zeewoncode.pinmall.support.SeckillOrderService;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 秒杀下单消息消费者
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.seckill", name = "mq-enabled", havingValue = "true")
public class SeckillOrderConsumer {

    /** 秒杀订单落库服务 */
    private final SeckillOrderService orderService;
    /** 秒杀失败补偿服务 */
    private final SeckillCompensationService compensationService;
    /** 秒杀下单消息生产者，用于投递延迟重试消息 */
    private final SeckillOrderProducer producer;
    /** 指标注册表，用于统计重试结果分布 */
    private final MeterRegistry meterRegistry;

    /**
     * 记录秒杀消息重试结果指标
     *
     * @param result 结果标签：requeued（已投递延迟重试）、publish_failed（重投失败）、exhausted（重试耗尽）
     */
    private void countRetry(String result) {
        meterRegistry.counter("pinmall.seckill.retry", "result", result).increment();
    }

    /**
     * 消费秒杀下单消息：业务成功或已明确失败都 ack；
     * 未知异常在重试次数未耗尽时投递到延迟重试队列并 ack，等待到期后重新消费；
     * 重试耗尽或重试投递失败时写入失败结果、回滚 Redis 预扣库存并 nack（转入死信队列）
     *
     * @param message    秒杀下单消息
     * @param channel    RabbitMQ 信道，用于手动 ack / nack
     * @param tag        消息投递标签
     * @param retryCount 已重试次数（首次消费为空）
     * @throws IOException ack / nack 失败时抛出
     */
    @RabbitListener(queues = SeckillRabbitConfig.ORDER_QUEUE)
    public void onMessage(SeckillOrderMessage message,
                          Channel channel,
                          @Header(AmqpHeaders.DELIVERY_TAG) long tag,
                          @Header(value = SeckillRabbitConfig.RETRY_COUNT_HEADER,
                                  required = false) Integer retryCount)
            throws IOException {
        MDC.put(TraceIdFilter.TRACE_ID, "mq-" + message.getRequestId());
        try {
            try {
                Long orderId = orderService.handle(message);
                compensationService.markSuccess(message, orderId);
                channel.basicAck(tag, false);
            } catch (SeckillSoldOutException e) {
                log.warn("秒杀数据库库存不足, requestId={}", message.getRequestId());
                compensationService.markFailed(message, "库存不足");
                channel.basicAck(tag, false);
            } catch (BaseException e) {
                log.warn("秒杀业务失败, requestId={}, reason={}",
                        message.getRequestId(), e.getMessage());
                compensationService.markFailed(message, e.getMessage());
                channel.basicAck(tag, false);
            } catch (Exception e) {
                int currentRetry = retryCount == null ? 0 : retryCount;
                if (currentRetry < SeckillRabbitConfig.MAX_RETRIES) {
                    int nextRetry = currentRetry + 1;
                    try {
                        producer.sendToRetry(message, nextRetry);
                        countRetry("requeued");
                        log.warn("秒杀消费异常，转入第 {}/{} 次重试, requestId={}",
                                nextRetry, SeckillRabbitConfig.MAX_RETRIES,
                                message.getRequestId(), e);
                        channel.basicAck(tag, false);
                        return;
                    } catch (Exception retryError) {
                        countRetry("publish_failed");
                        log.error("秒杀重试消息投递失败，执行失败补偿, requestId={}",
                                message.getRequestId(), retryError);
                    }
                } else {
                    countRetry("exhausted");
                    log.error("秒杀消费重试次数已耗尽, requestId={}, retryCount={}",
                            message.getRequestId(), currentRetry, e);
                }
                try {
                    // 重试耗尽或投递失败：写失败结果并回滚 Redis 预扣库存
                    compensationService.markFailed(message, "系统异常");
                } catch (Exception compensateError) {
                    log.error("秒杀消费异常补偿失败, requestId={}",
                            message.getRequestId(), compensateError);
                }
                channel.basicNack(tag, false, false);
            }
        } finally {
            MDC.remove(TraceIdFilter.TRACE_ID);
        }
    }
}
