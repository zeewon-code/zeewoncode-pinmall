package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 订单结算预览展示对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderPreviewVO implements Serializable {

    /** 商品总金额（元） */
    private BigDecimal totalAmount;
    private BigDecimal discountAmount; // 优惠总额（优惠券）
    private BigDecimal shippingFee; // 运费
    /** 应付金额（元） */
    private BigDecimal payableAmount;
}
