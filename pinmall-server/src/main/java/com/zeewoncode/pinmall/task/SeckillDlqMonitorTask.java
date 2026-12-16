package com.zeewoncode.pinmall.task;

import com.zeewoncode.pinmall.config.SeckillRabbitConfig;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 秒杀死信队列深度采样：定时读取死信队列消息数并暴露为指标，
 * 配合 Prometheus 告警及时发现重试耗尽或补偿失败的消息
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.seckill", name = "mq-enabled", havingValue = "true")
public class SeckillDlqMonitorTask {

    /** RabbitMQ 模板，用于被动查询死信队列消息数 */
    private final RabbitTemplate rabbitTemplate;
    /** 指标注册表 */
    private final MeterRegistry meterRegistry;
    /** 死信队列当前消息数，采样失败时保留上次值 */
    private final AtomicInteger dlqMessages = new AtomicInteger();

    /**
     * 注册死信队列深度指标
     */
    @PostConstruct
    void initMetrics() {
        Gauge.builder("pinmall.seckill.dlq.messages", dlqMessages, AtomicInteger::get)
                .description("秒杀死信队列当前积压消息数量")
                .register(meterRegistry);
    }

    /**
     * 定时采样死信队列深度；MQ 不可用时只记录 debug 日志，不影响业务
     */
    @Scheduled(fixedDelayString = "${app.seckill.dlq-monitor-delay-ms:30000}")
    public void sample() {
        try {
            Integer count = rabbitTemplate.execute(channel ->
                    channel.queueDeclarePassive(SeckillRabbitConfig.DLQ).getMessageCount());
            if (count != null) {
                dlqMessages.set(count);
            }
        } catch (Exception e) {
            log.debug("采样秒杀死信队列深度失败: {}", e.getMessage());
        }
    }
}
