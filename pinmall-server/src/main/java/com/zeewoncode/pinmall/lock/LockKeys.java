package com.zeewoncode.pinmall.lock;

/**
 * 分布式锁 key 统一定义
 */
public final class LockKeys {

    /** 分布式锁 key 统一前缀 */
    private static final String PREFIX = "pinmall:lock:";

    /** 工具类，禁止实例化 */
    private LockKeys() {
    }

    /**
     * 下单锁 key：同一用户同一时刻只允许一个下单请求
     *
     * @param userId 用户 ID
     * @return 完整锁 key
     */
    public static String orderCreate(Long userId) {
        return PREFIX + "order:create:" + userId;
    }

    /**
     * 秒杀请求锁 key：同一 requestId 串行处理，避免并发重复预扣库存
     *
     * @param requestId 秒杀请求 ID
     * @return 完整锁 key
     */
    public static String seckillRequest(String requestId) {
        return PREFIX + "seckill:request:" + requestId;
    }

    /**
     * 定时任务锁 key：保证多实例部署时同一任务只执行一次
     *
     * @param name 任务名称
     * @return 完整锁 key
     */
    public static String task(String name) {
        return PREFIX + "task:" + name;
    }
}
