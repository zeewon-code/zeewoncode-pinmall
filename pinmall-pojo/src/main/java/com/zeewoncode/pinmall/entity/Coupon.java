package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 优惠券实体，对应 coupon 表
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Coupon implements Serializable {

    /** 主键 ID */
    private Long id;
    /** 优惠券标题 */
    private String title;
    /** 优惠券类型 */
    private Integer type;
    /** 使用门槛金额（元） */
    private BigDecimal conditionAmount;
    /** 优惠金额（元） */
    private BigDecimal discountAmount;
    /** 折扣率 */
    private BigDecimal discountRate;
    /** 生效时间 */
    private LocalDateTime validFrom;
    /** 失效时间 */
    private LocalDateTime validTo;
    /** 发放总量 */
    private Integer total;
    /** 已发放数量 */
    private Integer issued;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
