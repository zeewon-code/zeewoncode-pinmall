package com.zeewoncode.pinmall.support;

import com.zeewoncode.pinmall.entity.Coupon;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class CouponDiscountCalculatorTest {

    @Test
    void fullReductionMeetsCondition() {
        Coupon coupon = Coupon.builder()
                .type(1)
                .conditionAmount(new BigDecimal("100.00"))
                .discountAmount(new BigDecimal("10.00"))
                .build();

        CouponDiscountCalculator.Result result =
                CouponDiscountCalculator.calculate(coupon, new BigDecimal("100.00"));

        assertThat(result.conditionMet()).isTrue();
        assertThat(result.discountAmount()).isEqualByComparingTo("10.00");
    }

    @Test
    void fullReductionBelowConditionReturnsZero() {
        Coupon coupon = Coupon.builder()
                .type(1)
                .conditionAmount(new BigDecimal("100.00"))
                .discountAmount(new BigDecimal("10.00"))
                .build();

        CouponDiscountCalculator.Result result =
                CouponDiscountCalculator.calculate(coupon, new BigDecimal("99.99"));

        assertThat(result.conditionMet()).isFalse();
        assertThat(result.discountAmount()).isEqualByComparingTo("0.00");
    }

    @Test
    void discountCouponAppliesRate() {
        Coupon coupon = Coupon.builder()
                .type(2)
                .conditionAmount(new BigDecimal("100.00"))
                .discountRate(new BigDecimal("0.80"))
                .build();

        CouponDiscountCalculator.Result result =
                CouponDiscountCalculator.calculate(coupon, new BigDecimal("200.00"));

        assertThat(result.conditionMet()).isTrue();
        assertThat(result.discountAmount()).isEqualByComparingTo("40.00");
    }

    @Test
    void discountCouponBelowConditionReturnsZero() {
        Coupon coupon = Coupon.builder()
                .type(2)
                .conditionAmount(new BigDecimal("100.00"))
                .discountRate(new BigDecimal("0.80"))
                .build();

        CouponDiscountCalculator.Result result =
                CouponDiscountCalculator.calculate(coupon, new BigDecimal("50.00"));

        assertThat(result.conditionMet()).isFalse();
        assertThat(result.discountAmount()).isEqualByComparingTo("0.00");
    }

    @Test
    void discountCouponRoundsHalfUp() {
        Coupon coupon = Coupon.builder()
                .type(2)
                .discountRate(new BigDecimal("0.85"))
                .build();

        CouponDiscountCalculator.Result result =
                CouponDiscountCalculator.calculate(coupon, new BigDecimal("99.99"));

        assertThat(result.conditionMet()).isTrue();
        assertThat(result.discountAmount()).isEqualByComparingTo("15.00");
    }

    @Test
    void missingConditionIsTreatedAsMet() {
        Coupon coupon = Coupon.builder()
                .type(1)
                .discountAmount(new BigDecimal("5.00"))
                .build();

        CouponDiscountCalculator.Result result =
                CouponDiscountCalculator.calculate(coupon, new BigDecimal("30.00"));

        assertThat(result.conditionMet()).isTrue();
        assertThat(result.discountAmount()).isEqualByComparingTo("5.00");
    }
}
