package com.zeewoncode.pinmall.support;

import com.zeewoncode.pinmall.entity.Coupon;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 优惠券抵扣金额计算：
 * 满减券按固定金额抵扣；折扣券按商品总额乘以（1 - 折扣率）抵扣。
 */
public final class CouponDiscountCalculator {

    /**
     * 工具类禁止实例化。
     */
    private CouponDiscountCalculator() {
    }

    /**
     * 计算结果。
     *
     * @param discountAmount 抵扣金额，保留 2 位小数，不满足条件时为 0
     * @param conditionMet   是否满足优惠券使用门槛
     */
    public record Result(BigDecimal discountAmount, boolean conditionMet) {
    }

    /**
     * 计算优惠券对指定商品总额的抵扣金额。
     * 满减券（type=1）按固定面额抵扣，折扣券按总额 ×（1 - 折扣率）抵扣；
     * 未达门槛或对应配置缺失时抵扣为 0，但 conditionMet 仍反映门槛是否达成，方便前端区分提示。
     *
     * @param coupon      优惠券模板
     * @param totalAmount 参与计算的活动商品总额
     * @return 抵扣金额与门槛是否满足
     */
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
