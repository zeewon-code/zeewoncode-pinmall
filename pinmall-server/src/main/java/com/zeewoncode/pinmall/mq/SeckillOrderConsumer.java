package com.zeewoncode.pinmall.mq;

import com.rabbitmq.client.Channel;
import com.zeewoncode.pinmall.config.SeckillRabbitConfig;
import com.zeewoncode.pinmall.config.TraceIdFilter;
import com.zeewoncode.pinmall.dto.SeckillOrderMessage;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.exception.SeckillSoldOutException;
import com.zeewoncode.pinmall.support.SeckillCompensationService;
import com.zeewoncode.pinmall.support.SeckillOrderService;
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

    /**
     * 消费秒杀下单消息：业务成功或已明确失败都 ack，未知异常 nack 且不重回队列，
     * 同时写入失败结果并回滚 Redis 预扣库存
     *
     * @param message 秒杀下单消息
     * @param channel RabbitMQ 信道，用于手动 ack / nack
     * @param tag     消息投递标签
     * @throws IOException ack / nack 失败时抛出
     */
    @RabbitListener(queues = SeckillRabbitConfig.ORDER_QUEUE)
    public void onMessage(SeckillOrderMessage message,
                          Channel channel,
                          @Header(AmqpHeaders.DELIVERY_TAG) long tag)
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
                log.error("秒杀消费异常, requestId={}", message.getRequestId(), e);
                try {
                    // 未知异常同样先补偿：写失败结果并回滚 Redis 预扣库存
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
