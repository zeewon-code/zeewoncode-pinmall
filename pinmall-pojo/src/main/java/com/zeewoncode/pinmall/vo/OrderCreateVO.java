package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单创建结果展示对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderCreateVO implements Serializable {

    /** 订单 ID */
    private Long orderId;
    /** 订单编号 */
    private String orderNo;
    /** 应付金额（元） */
    private BigDecimal payableAmount;
    private LocalDateTime payExpireTime; //支付过期时间
}
