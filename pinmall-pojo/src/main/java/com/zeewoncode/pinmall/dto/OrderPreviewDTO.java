package com.zeewoncode.pinmall.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 订单结算预览请求参数
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderPreviewDTO implements Serializable {

    /** 待结算的商品明细列表 */
    private List<OrderItemDTO> items;
    /** 使用的用户优惠券 ID，不使用优惠券时为空 */
    private Long userCouponId;
}
