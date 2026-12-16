package com.zeewoncode.pinmall.config;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * Redisson 配置：复用 Spring Data Redis 的连接参数创建单机模式客户端
 */
@Configuration
public class RedissonConfig {

    /**
     * 创建 Redisson 客户端（容器关闭时自动 shutdown）
     *
     * @param host     Redis 主机，默认 localhost
     * @param port     Redis 端口，默认 6379
     * @param password Redis 密码，为空表示无密码
     * @param database Redis 库索引，默认 0
     * @return Redisson 客户端
     */
    @Bean(destroyMethod = "shutdown")
    public RedissonClient redissonClient(
            @Value("${spring.data.redis.host:localhost}") String host,
            @Value("${spring.data.redis.port:6379}") int port,
            @Value("${spring.data.redis.password:}") String password,
            @Value("${spring.data.redis.database:0}") int database) {

        Config config = new Config();
        config.setLazyInitialization(true);
        config.useSingleServer()
                .setAddress("redis://" + host + ":" + port)
                .setPassword(StringUtils.hasText(password) ? password : null)
                .setDatabase(database)
                .setConnectionMinimumIdleSize(5)
                .setConnectionPoolSize(20);

        return Redisson.create(config);
    }
}
