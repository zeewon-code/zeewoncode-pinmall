package com.zeewoncode.pinmall.exception;

/**
 * 数据库库存不足（Redis 与数据库不一致时出现），消费者据此做补偿
 */
public class SeckillSoldOutException extends RuntimeException {

    /** 秒杀请求 ID，用于定位与补偿 */
    private final String requestId;

    /**
     * 构造库存不足异常
     *
     * @param requestId 出现不一致的秒杀请求 ID，用于定位与补偿
     */
    public SeckillSoldOutException(String requestId) {
        super("seckill sold out");
        this.requestId = requestId;
    }

    /**
     * 获取秒杀请求 ID
     *
     * @return 秒杀请求 ID
     */
    public String getRequestId() {
        return requestId;
    }
}
