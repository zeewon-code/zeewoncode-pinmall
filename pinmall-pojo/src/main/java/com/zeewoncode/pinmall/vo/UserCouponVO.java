package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户优惠券展示对象
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class UserCouponVO implements Serializable {

    /** 用户优惠券 ID */
    private Long id;
    /** 优惠券名称 */
    private String title;
    /** 优惠券类型 */
    private Integer type;
    /** 使用门槛金额（元） */
    private BigDecimal conditionAmount;
    /** 优惠金额（元） */
    private BigDecimal discountAmount;
    /** 折扣率（0~1） */
    private BigDecimal discountRate;
    private Integer status; //0未使用 1已使用 2已过期
    /** 有效期截止时间 */
    private LocalDateTime validTo;
    private Integer usable; // 0不能使用，1能使用
}
