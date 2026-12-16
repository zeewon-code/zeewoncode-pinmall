package com.zeewoncode.pinmall.cache;

import com.zeewoncode.pinmall.config.SeckillRedisConfig;
import com.zeewoncode.pinmall.entity.SeckillActivity;
import com.zeewoncode.pinmall.entity.SeckillSku;
import com.zeewoncode.pinmall.mapper.SeckillActivityMapper;
import com.zeewoncode.pinmall.mapper.SeckillSkuMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Testcontainers(disabledWithoutDocker = true)
class SeckillStockServiceIntegrationTest {

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    private static LettuceConnectionFactory connectionFactory;
    private static StringRedisTemplate redisTemplate;
    private static SeckillSkuMapper seckillSkuMapper;
    private static SeckillActivityMapper activityMapper;
    private static SeckillStockService stockService;

    @BeforeAll
    static void setUp() {
        RedisStandaloneConfiguration redisConfig = new RedisStandaloneConfiguration(
                REDIS.getHost(), REDIS.getMappedPort(6379));
        connectionFactory = new LettuceConnectionFactory(redisConfig);
        connectionFactory.afterPropertiesSet();
        redisTemplate = new StringRedisTemplate(connectionFactory);
        redisTemplate.afterPropertiesSet();

        seckillSkuMapper = mock(SeckillSkuMapper.class);
        activityMapper = mock(SeckillActivityMapper.class);
        SeckillRedisConfig scripts = new SeckillRedisConfig();
        DefaultRedisScript<Long> deductScript = scripts.seckillDeductScript();
        DefaultRedisScript<Long> rollbackScript = scripts.seckillRollbackScript();
        stockService = new SeckillStockService(redisTemplate, seckillSkuMapper,
                activityMapper, deductScript, rollbackScript);
    }

    @AfterAll
    static void tearDown() {
        if (connectionFactory != null) {
            connectionFactory.destroy();
        }
    }

    @Test
    void warmUpDeductIsAtomicPerUserAndEnforcesStock() {
        long skuId = 101L;
        stubSeckillSku(skuId, 2);

        stockService.warmUp(skuId);
        assertThat(stockService.getStock(skuId)).isEqualTo(2);

        assertThat(stockService.tryAcquire(skuId, 1L)).isEqualTo(1L);
        assertThat(stockService.tryAcquire(skuId, 1L)).isEqualTo(-2L);
        assertThat(stockService.getStock(skuId)).isEqualTo(1);

        assertThat(stockService.tryAcquire(skuId, 2L)).isEqualTo(0L);
        assertThat(stockService.tryAcquire(skuId, 3L)).isEqualTo(-1L);
        assertThat(stockService.getStock(skuId)).isZero();
    }

    @Test
    void rollbackRestoresStockAndReleasesUser() {
        long skuId = 102L;
        stubSeckillSku(skuId, 1);

        stockService.warmUp(skuId);
        assertThat(stockService.tryAcquire(skuId, 1L)).isEqualTo(0L);
        assertThat(stockService.tryAcquire(skuId, 1L)).isEqualTo(-2L);

        stockService.rollback(skuId, 1L);
        assertThat(stockService.getStock(skuId)).isEqualTo(1);

        // 回滚后同一用户可再次抢购
        assertThat(stockService.tryAcquire(skuId, 1L)).isEqualTo(0L);
    }

    private void stubSeckillSku(long skuId, int availableStock) {
        when(seckillSkuMapper.selectById(skuId)).thenReturn(
                SeckillSku.builder()
                        .id(skuId)
                        .activityId(200L)
                        .availableStock(availableStock)
                        .build());
        when(activityMapper.selectById(200L)).thenReturn(
                SeckillActivity.builder()
                        .id(200L)
                        .status(1)
                        .endTime(LocalDateTime.now().plusHours(1))
                        .build());
    }
}
