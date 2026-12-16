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

    /** 秒杀下单交换机名称 */
    public static final String EXCHANGE = "pinmall.seckill.exchange";
    /** 秒杀下单队列名称 */
    public static final String ORDER_QUEUE = "pinmall.seckill.order.queue";
    /** 秒杀下单路由键 */
    public static final String ORDER_ROUTING_KEY = "pinmall.seckill.order";

    /** 秒杀死信交换机名称 */
    public static final String DLX = "pinmall.seckill.dlx";
    /** 秒杀死信队列名称 */
    public static final String DLQ = "pinmall.seckill.order.dlq";
    /** 秒杀死信路由键 */
    public static final String DLQ_ROUTING_KEY = "pinmall.seckill.order.dlq";

    /**
     * 秒杀 RabbitTemplate 定制：开启 mandatory 与发送确认回调，
     * 消息未到达交换机或无法路由时记录错误日志，便于补偿
     *
     * @return RabbitTemplate 定制器
     */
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

    /**
     * 秒杀下单交换机（Direct，持久化）
     *
     * @return 交换机实例
     */
    @Bean
    public DirectExchange seckillExchange() {
        return new DirectExchange(EXCHANGE, true, false);
    }

    /**
     * 秒杀下单队列（持久化），消费失败或拒绝的消息转入死信交换机
     *
     * @return 队列实例
     */
    @Bean
    public Queue seckillOrderQueue() {
        Map<String, Object> args = new HashMap<>();
        args.put("x-dead-letter-exchange", DLX);
        args.put("x-dead-letter-routing-key", DLQ_ROUTING_KEY);
        return QueueBuilder.durable(ORDER_QUEUE).withArguments(args).build();
    }

    /**
     * 绑定下单队列到秒杀交换机
     *
     * @return 绑定关系
     */
    @Bean
    public Binding seckillOrderBinding() {
        return BindingBuilder.bind(seckillOrderQueue())
                .to(seckillExchange())
                .with(ORDER_ROUTING_KEY);
    }

    /**
     * 死信交换机（Direct，持久化），用于承接被拒绝的下单消息
     *
     * @return 死信交换机实例
     */
    @Bean
    public DirectExchange seckillDlx() {
        return new DirectExchange(DLX, true, false);
    }

    /**
     * 秒杀死信队列（持久化），保留无法处理的消息供人工排查
     *
     * @return 死信队列实例
     */
    @Bean
    public Queue seckillOrderDlq() {
        return QueueBuilder.durable(DLQ).build();
    }

    /**
     * 绑定死信队列到死信交换机
     *
     * @return 绑定关系
     */
    @Bean
    public Binding seckillDlqBinding() {
        return BindingBuilder.bind(seckillOrderDlq())
                .to(seckillDlx())
                .with(DLQ_ROUTING_KEY);
    }

    /**
     * 秒杀消息 JSON 转换器，复用全局 ObjectMapper 以保持金额等序列化规则一致
     *
     * @param objectMapper 全局 JSON 序列化工具
     * @return 消息转换器
     */
    @Bean
    public MessageConverter seckillMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
