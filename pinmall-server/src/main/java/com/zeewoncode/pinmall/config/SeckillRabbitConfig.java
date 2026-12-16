package com.zeewoncode.pinmall.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.amqp.RabbitTemplateCustomizer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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

    /** 秒杀消息重试次数消息头 */
    public static final String RETRY_COUNT_HEADER = "x-retry-count";
    /** 秒杀最大重试次数 */
    public static final int MAX_RETRIES = 3;
    /** 秒杀重试路由键前缀 */
    private static final String RETRY_ROUTING_PREFIX = "pinmall.seckill.order.retry.";
    /** 秒杀重试队列名前缀 */
    private static final String RETRY_QUEUE_PREFIX = "pinmall.seckill.order.retry.queue.";
    /** 各次重试的延迟时间（毫秒）：1s / 5s / 15s */
    private static final long[] RETRY_DELAYS_MS = {1000L, 5000L, 15000L};

    /**
     * 计算第 N 次重试使用的路由键
     *
     * @param retryCount 重试序号（1 ~ MAX_RETRIES）
     * @return 重试路由键
     */
    public static String retryRoutingKey(int retryCount) {
        checkRetryCount(retryCount);
        return RETRY_ROUTING_PREFIX + retryCount;
    }

    /**
     * 计算第 N 次重试使用的延迟队列名称
     *
     * @param retryCount 重试序号（1 ~ MAX_RETRIES）
     * @return 重试队列名称
     */
    public static String retryQueueName(int retryCount) {
        checkRetryCount(retryCount);
        return RETRY_QUEUE_PREFIX + retryCount;
    }

    /**
     * 校验重试序号范围
     *
     * @param retryCount 重试序号
     */
    private static void checkRetryCount(int retryCount) {
        if (retryCount < 1 || retryCount > MAX_RETRIES) {
            throw new IllegalArgumentException("秒杀重试序号超出范围: " + retryCount);
        }
    }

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
     * 秒杀下单延迟重试拓扑：3 个带 TTL 的重试队列（1s / 5s / 15s），
     * 消息到期后通过死信路由回下单队列，供消费端对未知异常做有限次退避重试
     *
     * @return 重试队列与绑定声明集合
     */
    @Bean
    public Declarables seckillRetryTopology() {
        List<Declarable> declarables = new ArrayList<>();
        for (int i = 1; i <= MAX_RETRIES; i++) {
            Queue retryQueue = QueueBuilder.durable(retryQueueName(i))
                    .ttl((int) RETRY_DELAYS_MS[i - 1])
                    .deadLetterExchange(EXCHANGE)
                    .deadLetterRoutingKey(ORDER_ROUTING_KEY)
                    .build();
            declarables.add(retryQueue);
            declarables.add(BindingBuilder.bind(retryQueue)
                    .to(seckillExchange())
                    .with(retryRoutingKey(i)));
        }
        return new Declarables(declarables);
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
