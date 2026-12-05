package com.zeewoncode.pinmall.cache;

/**
 * 秒杀 Redis key 统一定义
 */
public final class SeckillKeys {

    private static final String PREFIX = "pinmall:seckill:";

    private SeckillKeys() {
    }

    public static String stock(Long seckillSkuId) {
        return PREFIX + "stock:" + seckillSkuId;
    }

    public static String users(Long seckillSkuId) {
        return PREFIX + "users:" + seckillSkuId;
    }

    public static String result(String requestId) {
        return PREFIX + "result:" + requestId;
    }

    public static String rate(Long userId) {
        return PREFIX + "rate:" + userId;
    }
}
