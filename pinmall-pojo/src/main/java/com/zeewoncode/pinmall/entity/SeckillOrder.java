package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 秒杀下单记录，用于幂等、结果查询和补偿
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeckillOrder implements Serializable {

    /** 主键 ID */
    private Long id;
    /** 请求幂等 ID */
    private String requestId;
    /** 用户 ID */
    private Long userId;
    /** 秒杀活动 ID */
    private Long activityId;
    /** 秒杀商品 ID */
    private Long seckillSkuId;
    /** 订单 ID */
    private Long orderId;
    /** 秒杀下单状态 */
    private Integer status;
    /** 失败原因 */
    private String failReason;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
}
