package com.zeewoncode.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ExpiringCouponDTO {
    private Long userCouponId;
    private Long userId;
    private Long couponId;
    private String title;
    private LocalDateTime validTo;
}