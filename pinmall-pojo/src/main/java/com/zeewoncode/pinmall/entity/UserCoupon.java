package com.zeewoncode.pinmall.entity;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 用户优惠券实体，对应 user_coupon 表
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class UserCoupon {

    /** 主键 ID */
    private Long id;
    /** 用户 ID */
    private Long userId;
    /** 优惠券 ID */
    private Long couponId;
    /** 优惠券使用状态 */
    private Integer status;
    /** 使用订单 ID */
    private Long orderId;
    /** 领取时间 */
    private LocalDateTime receiveAt;
    /** 使用时间 */
    private LocalDateTime usedAt;
}
