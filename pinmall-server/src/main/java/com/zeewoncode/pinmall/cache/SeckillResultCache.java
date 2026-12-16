package com.zeewoncode.pinmall.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zeewoncode.pinmall.vo.SeckillResultVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 秒杀结果缓存，供前端轮询
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeckillResultCache {

    /** 结果缓存有效期 */
    private static final Duration TTL = Duration.ofMinutes(10);

    /** Redis 模板 */
    private final StringRedisTemplate redisTemplate;
    /** JSON 序列化工具 */
    private final ObjectMapper objectMapper;

    /**
     * 写入秒杀结果，TTL 10 分钟，供前端轮询读取
     *
     * @param result 秒杀结果视图对象
     */
    public void save(SeckillResultVO result) {
        try {
            redisTemplate.opsForValue().set(
                    SeckillKeys.result(result.getRequestId()),
                    objectMapper.writeValueAsString(result),
                    TTL);
        } catch (Exception e) {
            log.warn("写入秒杀结果缓存失败, requestId={}", result.getRequestId(), e);
        }
    }

    /**
     * 按请求 ID 读取秒杀结果
     *
     * @param requestId 秒杀请求 ID
     * @return 秒杀结果，未生成或读取失败返回 null
     */
    public SeckillResultVO get(String requestId) {
        try {
            String json = redisTemplate.opsForValue()
                    .get(SeckillKeys.result(requestId));
            if (json == null) {
                return null;
            }
            return objectMapper.readValue(json, SeckillResultVO.class);
        } catch (Exception e) {
            log.warn("读取秒杀结果缓存失败, requestId={}", requestId, e);
            return null;
        }
    }

    /**
     * 删除秒杀结果缓存
     *
     * @param requestId 秒杀请求 ID
     */
    public void delete(String requestId) {
        try {
            redisTemplate.delete(SeckillKeys.result(requestId));
        } catch (Exception e) {
            log.warn("删除秒杀结果缓存失败, requestId={}", requestId, e);
        }
    }
}
