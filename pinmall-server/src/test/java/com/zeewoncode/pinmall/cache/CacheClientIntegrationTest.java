package com.zeewoncode.pinmall.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers(disabledWithoutDocker = true)
class CacheClientIntegrationTest {

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    private static final TypeReference<Map<String, String>> MAP_TYPE = new TypeReference<>() {
    };

    private static LettuceConnectionFactory connectionFactory;
    private static RedissonClient redissonClient;
    private static CacheClient cacheClient;
    private static SimpleMeterRegistry meterRegistry;

    @BeforeAll
    static void setUp() {
        String host = REDIS.getHost();
        int port = REDIS.getMappedPort(6379);

        RedisStandaloneConfiguration redisConfig = new RedisStandaloneConfiguration(host, port);
        connectionFactory = new LettuceConnectionFactory(redisConfig);
        connectionFactory.afterPropertiesSet();
        StringRedisTemplate redisTemplate = new StringRedisTemplate(connectionFactory);
        redisTemplate.afterPropertiesSet();

        Config redissonConfig = new Config();
        redissonConfig.useSingleServer().setAddress("redis://" + host + ":" + port);
        redissonClient = Redisson.create(redissonConfig);

        meterRegistry = new SimpleMeterRegistry();
        cacheClient = new CacheClient(redisTemplate, new ObjectMapper(),
                redissonClient, true, meterRegistry);
    }

    @AfterAll
    static void tearDown() {
        if (redissonClient != null) {
            redissonClient.shutdown();
        }
        if (connectionFactory != null) {
            connectionFactory.destroy();
        }
    }

    @Test
    void setAndGetRoundTrip() {
        cacheClient.set("it:cache:spu", Map.of("title", "测试商品"), Duration.ofMinutes(1));

        Map<String, String> cached = cacheClient.get("it:cache:spu", MAP_TYPE);

        assertThat(cached).containsEntry("title", "测试商品");
        Counter hit = meterRegistry.find("pinmall.cache.operations")
                .tags("op", "get", "result", "hit").counter();
        assertThat(hit).isNotNull();
        assertThat(hit.count()).isGreaterThan(0);
    }

    @Test
    void nullMarkerPreventsCachePenetration() {
        cacheClient.setNull("it:cache:null", Duration.ofMinutes(1));

        assertThat(cacheClient.isNullCached("it:cache:null")).isTrue();
        assertThat(cacheClient.get("it:cache:null", MAP_TYPE)).isNull();
    }

    @Test
    void mutexLoaderOnlyRunsOnce() {
        AtomicInteger loads = new AtomicInteger();
        Supplier<Map<String, String>> loader = () -> {
            loads.incrementAndGet();
            return Map.of("value", "loaded");
        };

        Map<String, String> first = cacheClient.getWithMutex(
                "it:cache:mutex", MAP_TYPE, Duration.ofMinutes(1), loader);
        Map<String, String> second = cacheClient.getWithMutex(
                "it:cache:mutex", MAP_TYPE, Duration.ofMinutes(1), loader);

        assertThat(first).containsEntry("value", "loaded");
        assertThat(second).containsEntry("value", "loaded");
        assertThat(loads).hasValue(1);
    }
}
