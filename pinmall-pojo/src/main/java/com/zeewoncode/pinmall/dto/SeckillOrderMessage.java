package com.zeewoncode.pinmall.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 秒杀异步下单消息
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeckillOrderMessage implements Serializable {

    /** 请求唯一标识，用于幂等处理 */
    private String requestId;
    /** 下单用户 ID */
    private Long userId;
    /** 秒杀活动 ID */
    private Long activityId;
    /** 秒杀商品项 ID */
    private Long seckillSkuId;
    /** 消息产生时间戳（毫秒） */
    private Long timestamp;
}
