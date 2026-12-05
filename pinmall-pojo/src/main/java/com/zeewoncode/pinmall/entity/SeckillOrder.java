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

    private Long id;
    private String requestId;
    private Long userId;
    private Long activityId;
    private Long seckillSkuId;
    private Long orderId;
    private Integer status;
    private String failReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
