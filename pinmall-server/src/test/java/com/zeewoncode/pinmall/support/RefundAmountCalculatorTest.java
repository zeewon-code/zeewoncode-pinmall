package com.zeewoncode.pinmall.support;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class RefundAmountCalculatorTest {

    @Test
    void payableRatioUsesActualPaidAmount() {
        BigDecimal ratio = RefundAmountCalculator.payableRatio(
                new BigDecimal("111.11"), new BigDecimal("100.00"));

        assertThat(ratio).isEqualByComparingTo(new BigDecimal("0.900009"));
    }

    @Test
    void payableRatioFallsBackToOneWhenTotalInvalid() {
        assertThat(RefundAmountCalculator.payableRatio(BigDecimal.ZERO, new BigDecimal("10.00")))
                .isEqualByComparingTo("1");
        assertThat(RefundAmountCalculator.payableRatio(null, new BigDecimal("10.00")))
                .isEqualByComparingTo("1");
        assertThat(RefundAmountCalculator.payableRatio(new BigDecimal("10.00"), null))
                .isEqualByComparingTo("1");
    }

    @Test
    void lineRefundRoundsHalfUp() {
        BigDecimal amount = RefundAmountCalculator.lineRefund(
                new BigDecimal("33.33"), 2, new BigDecimal("0.9"));

        assertThat(amount).isEqualByComparingTo("59.99");
    }

    @Test
    void allSelectedRefundsRemainingAmount() {
        BigDecimal amount = RefundAmountCalculator.resolve(
                new BigDecimal("50.00"), new BigDecimal("45.67"), true);

        assertThat(amount).isEqualByComparingTo("45.67");
    }

    @Test
    void partialRefundNeverExceedsRemainingAmount() {
        assertThat(RefundAmountCalculator.resolve(
                new BigDecimal("50.00"), new BigDecimal("40.00"), false))
                .isEqualByComparingTo("40.00");
        assertThat(RefundAmountCalculator.resolve(
                new BigDecimal("30.00"), new BigDecimal("40.00"), false))
                .isEqualByComparingTo("30.00");
    }
}
