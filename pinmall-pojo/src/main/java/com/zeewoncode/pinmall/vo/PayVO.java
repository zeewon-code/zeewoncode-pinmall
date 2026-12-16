package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 支付结果展示对象
 */
@Data
@NoArgsConstructor
@Builder
@AllArgsConstructor
public class PayVO implements Serializable {

    /** 订单 ID */
    private Long orderId;
    /** 支付记录 ID */
    private Long paymentId;
    /** 支付流水号 */
    private String paymentNo;
    /** 本次支付金额（元） */
    private BigDecimal paidAmount;
}
