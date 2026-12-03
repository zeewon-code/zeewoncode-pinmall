package com.zeewoncode.pinmall.constant;

import lombok.Getter;

@Getter
public enum NotificationType {

    ORDER(1, "ORDER"),
    SHIPMENT(2, "SHIPMENT"),
    COUPON(3, "COUPON"),
    GROUPON(4, "GROUPON"),
    SYSTEM(5, "SYSTEM");

    private final Integer type;
    private final String bizType;

    NotificationType(Integer type, String bizType) {
        this.type = type;
        this.bizType = bizType;
    }
}
