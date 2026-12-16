package com.zeewoncode.pinmall.mq;

import com.zeewoncode.pinmall.config.SeckillRabbitConfig;
import com.zeewoncode.pinmall.dto.SeckillOrderMessage;
import com.zeewoncode.pinmall.support.SeckillCompensationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * 秒杀下单消息生产者
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.seckill", name = "mq-enabled", havingValue = "true")
public class SeckillOrderProducer {

    /** RabbitMQ 发送模板 */
    private final RabbitTemplate rabbitTemplate;
    /** 秒杀失败补偿服务 */
    private final SeckillCompensationService compensationService;

    /**
     * 发送秒杀下单消息，异步监听发布确认；
     * 未到达交换机时执行补偿（写失败结果并回滚 Redis 预扣库存）
     *
     * @param message 秒杀下单消息
     */
    public void send(SeckillOrderMessage message) {
        CorrelationData correlationData =
                new CorrelationData(message.getRequestId());
        rabbitTemplate.convertAndSend(
                SeckillRabbitConfig.EXCHANGE,
                SeckillRabbitConfig.ORDER_ROUTING_KEY,
                message,
                correlationData);

        correlationData.getFuture().whenComplete((confirm, ex) -> {
            if (ex != null || confirm == null || !confirm.isAck()) {
                log.error("秒杀消息发送失败，执行补偿, requestId={}",
                        message.getRequestId(), ex);
                try {
                    // 写失败记录和结果缓存，并回滚 Redis 预扣库存
                    compensationService.markFailed(message, "消息发送失败");
                } catch (Exception compensateError) {
                    log.error("秒杀消息发送失败补偿异常, requestId={}",
                            message.getRequestId(), compensateError);
                }
            }
        });
    }

    /**
     * 投递消息到延迟重试队列：写入重试次数消息头并同步等待发布确认，
     * 确认失败或超时抛出异常，由消费端决定是否直接走失败补偿
     *
     * @param message    秒杀下单消息
     * @param retryCount 本次重试序号（1 ~ MAX_RETRIES）
     * @throws AmqpException 消息未到达交换机或未被 Broker 确认时抛出
     */
    public void sendToRetry(SeckillOrderMessage message, int retryCount) {
        CorrelationData correlationData = new CorrelationData(
                message.getRequestId() + ":retry:" + retryCount);
        rabbitTemplate.convertAndSend(
                SeckillRabbitConfig.EXCHANGE,
                SeckillRabbitConfig.retryRoutingKey(retryCount),
                message,
                msg -> {
                    msg.getMessageProperties().setHeader(
                            SeckillRabbitConfig.RETRY_COUNT_HEADER, retryCount);
                    return msg;
                },
                correlationData);
        try {
            CorrelationData.Confirm confirm = correlationData.getFuture().get(2, TimeUnit.SECONDS);
            if (confirm == null || !confirm.isAck()) {
                throw new AmqpException("秒杀重试消息未被 Broker 确认, requestId="
                        + message.getRequestId());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AmqpException("秒杀重试消息投递被中断", e);
        } catch (AmqpException e) {
            throw e;
        } catch (Exception e) {
            throw new AmqpException("秒杀重试消息投递失败", e);
        }
    }
}
