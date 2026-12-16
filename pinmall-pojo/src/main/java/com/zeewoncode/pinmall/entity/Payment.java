package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 支付记录实体，对应 payment 表
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Payment implements Serializable {

    /** 主键 ID */
    private Long id;
    /** 支付流水号 */
    private String paymentNo;
    /** 订单 ID */
    private Long orderId;
    /** 用户 ID */
    private Long userId;
    /** 支付金额（元） */
    private BigDecimal amount;
    /** 支付渠道 */
    private String channel;
    /** 支付状态 */
    private Integer status;
    /** 支付成功时间 */
    private LocalDateTime paidAt;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
