package com.zeewoncode.pinmall.support;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 退款金额计算：
 * 按实付金额与商品总额的比例分摊优惠，退货部分按行金额累计；
 * 当用户选择全部可退数量时直接退剩余金额，避免分摊四舍五入产生分差。
 */
public final class RefundAmountCalculator {

    /**
     * 工具类禁止实例化。
     */
    private RefundAmountCalculator() {
    }

    /**
     * 实付金额 / 商品总额，保留 6 位小数用于分摊。
     */
    public static BigDecimal payableRatio(BigDecimal totalAmount, BigDecimal payableAmount) {
        if (totalAmount == null || totalAmount.compareTo(BigDecimal.ZERO) <= 0
                || payableAmount == null) {
            return BigDecimal.ONE;
        }
        return payableAmount.divide(totalAmount, 6, RoundingMode.HALF_UP);
    }

    /**
     * 单个订单行按数量分摊后的退款金额。
     */
    public static BigDecimal lineRefund(BigDecimal price, int quantity, BigDecimal ratio) {
        return price.multiply(BigDecimal.valueOf(quantity))
                .multiply(ratio)
                .setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 计算本次退款总额：全部可退数量直接退剩余金额，否则按行金额累计且不超过剩余金额。
     */
    public static BigDecimal resolve(BigDecimal itemRefundSum,
                                     BigDecimal remaining,
                                     boolean allSelected) {
        BigDecimal amount = allSelected ? remaining : itemRefundSum.min(remaining);
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
