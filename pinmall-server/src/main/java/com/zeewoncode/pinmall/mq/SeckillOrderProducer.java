package com.zeewoncode.pinmall.mq;

import com.zeewoncode.pinmall.config.SeckillRabbitConfig;
import com.zeewoncode.pinmall.dto.SeckillOrderMessage;
import com.zeewoncode.pinmall.support.SeckillCompensationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 秒杀下单消息生产者
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.seckill", name = "mq-enabled", havingValue = "true")
public class SeckillOrderProducer {

    private final RabbitTemplate rabbitTemplate;
    private final SeckillCompensationService compensationService;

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
}
