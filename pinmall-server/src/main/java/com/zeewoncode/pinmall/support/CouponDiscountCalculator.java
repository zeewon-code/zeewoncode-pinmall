package com.zeewoncode.pinmall.support;

import com.zeewoncode.pinmall.entity.Coupon;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 优惠券抵扣金额计算：
 * 满减券按固定金额抵扣；折扣券按商品总额乘以（1 - 折扣率）抵扣。
 */
public final class CouponDiscountCalculator {

    private CouponDiscountCalculator() {
    }

    public record Result(BigDecimal discountAmount, boolean conditionMet) {
    }

    public static Result calculate(Coupon coupon, BigDecimal totalAmount) {
        BigDecimal total = totalAmount == null ? BigDecimal.ZERO : totalAmount;
        BigDecimal condition = coupon.getConditionAmount();
        boolean conditionMet = condition == null || total.compareTo(condition) >= 0;

        if (Integer.valueOf(1).equals(coupon.getType())) {
            if (!conditionMet || coupon.getDiscountAmount() == null) {
                return new Result(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), conditionMet);
            }
            return new Result(coupon.getDiscountAmount().setScale(2, RoundingMode.HALF_UP), true);
        }

        if (!conditionMet || coupon.getDiscountRate() == null) {
            return new Result(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), conditionMet);
        }
        BigDecimal discount = BigDecimal.ONE.subtract(coupon.getDiscountRate())
                .multiply(total)
                .setScale(2, RoundingMode.HALF_UP);
        return new Result(discount, true);
    }
}
