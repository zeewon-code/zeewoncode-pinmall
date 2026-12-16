package com.zeewoncode.pinmall.entity;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 优惠券领取记录实体，对应 coupon_record 表
 */
@Data
public class CouponRecord implements Serializable {

    /** 用户优惠券 ID */
    private Long userCouponId;
    /** 用户 ID */
    private Long userId;
    /** 用户昵称 */
    private String nickname;
    /** 优惠券使用状态 */
    private Integer status;
    /** 领取时间 */
    private LocalDateTime receivedAt;
    /** 使用时间 */
    private LocalDateTime usedAt;

}
