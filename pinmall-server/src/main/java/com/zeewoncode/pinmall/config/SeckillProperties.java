package com.zeewoncode.pinmall.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 秒杀配置
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.seckill")
public class SeckillProperties {

    /**
     * 是否启用 RabbitMQ 异步下单；false 时走同步模式，便于本地调试
     */
    private boolean mqEnabled = false;

    /**
     * 同一用户抢购最小间隔（秒）
     */
    private long rateLimitSeconds = 5;

    /**
     * 秒杀下单接口全局限流阈值（次/秒），保护后端与 MQ，与用户维度限流互补
     */
    private int globalRateLimit = 100;

    /**
     * 商家已删除的活动，在订单全部结清后保留多少天再物理清理
     */
    private int purgeRetentionDays = 30;
}
