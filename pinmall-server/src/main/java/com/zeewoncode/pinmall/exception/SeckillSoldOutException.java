package com.zeewoncode.pinmall.exception;

/**
 * 数据库库存不足（Redis 与数据库不一致时出现），消费者据此做补偿
 */
public class SeckillSoldOutException extends RuntimeException {

    private final String requestId;

    public SeckillSoldOutException(String requestId) {
        super("seckill sold out");
        this.requestId = requestId;
    }

    public String getRequestId() {
        return requestId;
    }
}
