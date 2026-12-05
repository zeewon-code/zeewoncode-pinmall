package com.zeewoncode.pinmall.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.amqp.RabbitTemplateCustomizer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

/**
 * 秒杀 RabbitMQ 拓扑
 */
@Slf4j
@Configuration
@ConditionalOnProperty(prefix = "app.seckill", name = "mq-enabled", havingValue = "true")
public class SeckillRabbitConfig {

    public static final String EXCHANGE = "pinmall.seckill.exchange";
    public static final String ORDER_QUEUE = "pinmall.seckill.order.queue";
    public static final String ORDER_ROUTING_KEY = "pinmall.seckill.order";

    public static final String DLX = "pinmall.seckill.dlx";
    public static final String DLQ = "pinmall.seckill.order.dlq";
    public static final String DLQ_ROUTING_KEY = "pinmall.seckill.order.dlq";

    @Bean
    public RabbitTemplateCustomizer seckillRabbitTemplateCustomizer() {
        return rabbitTemplate -> {
            rabbitTemplate.setMandatory(true);
            rabbitTemplate.setConfirmCallback((correlationData, ack, cause) -> {
                if (!ack) {
                    log.error("秒杀消息未到达交换机, requestId={}, cause={}",
                            correlationData == null ? null : correlationData.getId(), cause);
                }
            });
            rabbitTemplate.setReturnsCallback(returned -> log.error(
                    "秒杀消息无法路由, exchange={}, routingKey={}, reply={}",
                    returned.getExchange(), returned.getRoutingKey(),
                    returned.getReplyText()));
        };
    }

    @Bean
    public DirectExchange seckillExchange() {
        return new DirectExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue seckillOrderQueue() {
        Map<String, Object> args = new HashMap<>();
        args.put("x-dead-letter-exchange", DLX);
        args.put("x-dead-letter-routing-key", DLQ_ROUTING_KEY);
        return QueueBuilder.durable(ORDER_QUEUE).withArguments(args).build();
    }

    @Bean
    public Binding seckillOrderBinding() {
        return BindingBuilder.bind(seckillOrderQueue())
                .to(seckillExchange())
                .with(ORDER_ROUTING_KEY);
    }

    @Bean
    public DirectExchange seckillDlx() {
        return new DirectExchange(DLX, true, false);
    }

    @Bean
    public Queue seckillOrderDlq() {
        return QueueBuilder.durable(DLQ).build();
    }

    @Bean
    public Binding seckillDlqBinding() {
        return BindingBuilder.bind(seckillOrderDlq())
                .to(seckillDlx())
                .with(DLQ_ROUTING_KEY);
    }

    @Bean
    public MessageConverter seckillMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
