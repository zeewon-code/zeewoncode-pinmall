package com.zeewoncode.pinmall.cache;

/**
 * 秒杀 Redis key 统一定义
 */
public final class SeckillKeys {

    /** 秒杀 key 统一前缀 */
    private static final String PREFIX = "pinmall:seckill:";

    /** 工具类，禁止实例化 */
    private SeckillKeys() {
    }

    /**
     * 秒杀商品剩余库存 key
     *
     * @param seckillSkuId 秒杀商品 ID
     * @return 完整缓存 key
     */
    public static String stock(Long seckillSkuId) {
        return PREFIX + "stock:" + seckillSkuId;
    }

    /**
     * 已抢购用户集合 key，用于防重复下单
     *
     * @param seckillSkuId 秒杀商品 ID
     * @return 完整缓存 key
     */
    public static String users(Long seckillSkuId) {
        return PREFIX + "users:" + seckillSkuId;
    }

    /**
     * 秒杀结果 key，供前端按 requestId 轮询下单结果
     *
     * @param requestId 秒杀请求 ID
     * @return 完整缓存 key
     */
    public static String result(String requestId) {
        return PREFIX + "result:" + requestId;
    }

    /**
     * 秒杀限流 key，按用户维度统计请求频率
     *
     * @param userId 用户 ID
     * @return 完整缓存 key
     */
    public static String rate(Long userId) {
        return PREFIX + "rate:" + userId;
    }

    /**
     * 秒杀全局限流 key，按接口维度限制总请求速率
     *
     * @return 完整缓存 key
     */
    public static String globalRate() {
        return PREFIX + "rate:global";
    }
}
