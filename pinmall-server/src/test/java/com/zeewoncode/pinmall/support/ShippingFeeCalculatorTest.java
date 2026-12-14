package com.zeewoncode.pinmall.support;

import com.zeewoncode.pinmall.entity.Spu;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ShippingFeeCalculatorTest {

    @Test
    void allFreeShippingReturnsZero() {
        List<Spu> spus = List.of(spu(1, BigDecimal.ZERO), spu(1, new BigDecimal("12.00")));

        assertThat(ShippingFeeCalculator.calculate(spus))
                .isEqualByComparingTo("0.00");
    }

    @Test
    void mixedShippingTakesHighestFee() {
        List<Spu> spus = List.of(
                spu(1, BigDecimal.ZERO),
                spu(0, new BigDecimal("5.00")),
                spu(0, new BigDecimal("8.00")));

        assertThat(ShippingFeeCalculator.calculate(spus))
                .isEqualByComparingTo("8.00");
    }

    @Test
    void nullShippingFeeCountsAsZero() {
        List<Spu> spus = List.of(spu(0, null), spu(0, BigDecimal.ZERO));

        assertThat(ShippingFeeCalculator.calculate(spus))
                .isEqualByComparingTo("0.00");
    }

    @Test
    void nullListReturnsZero() {
        assertThat(ShippingFeeCalculator.calculate(null))
                .isEqualByComparingTo("0.00");
    }

    private Spu spu(int freeShipping, BigDecimal shippingFee) {
        return Spu.builder()
                .freeShipping(freeShipping)
                .shippingFee(shippingFee)
                .build();
    }
}
