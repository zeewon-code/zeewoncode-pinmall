package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 下单可用优惠券选项展示对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CouponOptionVO implements Serializable {
    /** 用户优惠券 ID */
    private Long userCouponId;
    /** 优惠券模板 ID */
    private Long couponId;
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
    /** 有效期截止时间 */
    private LocalDateTime validTo;

}
