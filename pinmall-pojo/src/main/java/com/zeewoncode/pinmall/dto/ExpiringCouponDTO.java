package com.zeewoncode.pinmall.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 临期优惠券提醒信息：用户优惠券、券标题与到期时间
 */
@Data
public class ExpiringCouponDTO {
    /** 用户优惠券 ID */
    private Long userCouponId;
    /** 持有该优惠券的用户 ID */
    private Long userId;
    /** 优惠券模板 ID */
    private Long couponId;
    /** 优惠券名称 */
    private String title;
    /** 优惠券到期时间 */
    private LocalDateTime validTo;
}