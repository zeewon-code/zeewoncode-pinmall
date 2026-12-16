package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 优惠券展示对象
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CouponVO implements Serializable {

    /** 优惠券 ID */
    private Long id;
    /** 优惠券名称 */
    private String title;
    /** 使用门槛金额（元） */
    private BigDecimal conditionAmount;
    /** 优惠金额（元） */
    private BigDecimal discountAmount;
    /** 折扣率（0~1） */
    private BigDecimal discountRate;
    /** 有效期截止时间 */
    private LocalDateTime validTo;
    /** 剩余可领取数量 */
    private Integer remain;
    /** 已发放数量 */
    private Integer issued;
    /** 优惠券类型 */
    private Integer type;
}
