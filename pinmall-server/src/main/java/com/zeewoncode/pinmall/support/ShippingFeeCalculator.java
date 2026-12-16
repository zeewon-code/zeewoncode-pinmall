package com.zeewoncode.pinmall.support;

import com.zeewoncode.pinmall.entity.Spu;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;

/**
 * 同一店铺订单的运费计算规则：
 * 全部包邮返回 0；存在不包邮商品时取其中最高的固定运费，运费不叠加。
 */
public final class ShippingFeeCalculator {

    /**
     * 工具类禁止实例化。
     */
    private ShippingFeeCalculator() {
    }

    /**
     * 计算同一店铺订单的运费。
     * 全部商品包邮时返回 0；否则取不包邮商品中最高的固定运费，运费不按件叠加，结果保留 2 位小数。
     *
     * @param spus 订单内商品 SPU 集合，可为 null
     * @return 运费金额
     */
    public static BigDecimal calculate(Collection<Spu> spus) {
        BigDecimal fee = BigDecimal.ZERO;
        if (spus != null) {
            for (Spu spu : spus) {
                if (spu == null || Integer.valueOf(1).equals(spu.getFreeShipping())) {
                    continue;
                }
                BigDecimal value = spu.getShippingFee() == null
                        ? BigDecimal.ZERO : spu.getShippingFee();
                if (value.compareTo(fee) > 0) {
                    fee = value;
                }
            }
        }
        return fee.setScale(2, RoundingMode.HALF_UP);
    }
}
