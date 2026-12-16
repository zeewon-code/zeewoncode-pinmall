package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 退款单实体，对应 refund 表
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Refund{

    /** 主键 ID */
    private Long id;
    /** 退款单号 */
    private String refundNo;
    /** 订单 ID */
    private Long orderId;
    /** 订单号 */
    private String orderNo;
    /** 用户 ID */
    private Long userId;
    /** 商家 ID */
    private Long merchantId;
    /** 支付记录 ID */
    private Long paymentId;
    /** 退款金额（元） */
    private BigDecimal amount;
    /** 退款原因类型 */
    private Integer reasonType;
    /** 退款原因描述 */
    private String reasonDesc;
    /** 退款状态 */
    private Integer status;
    /** 驳回原因 */
    private String rejectReason;
    /** 退款方式 */
    private Integer refundType;
    /** 退货状态 */
    private Integer returnStatus;
    /** 退货快递公司 */
    private String returnCarrier;
    /** 退货运单号 */
    private String returnTrackingNo;
    /** 退货发货时间 */
    private LocalDateTime returnShippedAt;
    /** 退货收货人 */
    private String returnReceiver;
    /** 退货联系电话 */
    private String returnPhone;
    /** 退货收货地址 */
    private String returnAddress;
    /** 退货签收时间 */
    private LocalDateTime receivedAt;
    /** 申请时间 */
    private LocalDateTime appliedAt;
    /** 审核时间 */
    private LocalDateTime auditedAt;
    /** 退款到账时间 */
    private LocalDateTime refundedAt;
}
