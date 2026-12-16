package com.zeewoncode.pinmall.constant;

import lombok.Getter;

/**
 * 通知消息类型枚举：订单、发货、优惠券、拼团、系统等业务类型
 */
@Getter
public enum NotificationType {

    /** 订单通知 */
    ORDER(1, "ORDER"),
    /** 发货通知 */
    SHIPMENT(2, "SHIPMENT"),
    /** 优惠券通知 */
    COUPON(3, "COUPON"),
    /** 拼团通知 */
    GROUPON(4, "GROUPON"),
    /** 系统通知 */
    SYSTEM(5, "SYSTEM");

    /** 类型编码 */
    private final Integer type;
    /** 业务类型标识 */
    private final String bizType;

    NotificationType(Integer type, String bizType) {
        this.type = type;
        this.bizType = bizType;
    }
}
