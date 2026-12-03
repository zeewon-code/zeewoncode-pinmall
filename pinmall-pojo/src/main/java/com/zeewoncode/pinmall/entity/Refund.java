package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Refund{

    private Long id;
    private String refundNo;
    private Long orderId;
    private String orderNo;
    private Long userId;
    private Long merchantId;
    private Long paymentId;
    private BigDecimal amount;
    private Integer reasonType;
    private String reasonDesc;
    private Integer status;
    private String rejectReason;
    private Integer refundType;
    private Integer returnStatus;
    private String returnCarrier;
    private String returnTrackingNo;
    private LocalDateTime returnShippedAt;
    private String returnReceiver;
    private String returnPhone;
    private String returnAddress;
    private LocalDateTime receivedAt;
    private LocalDateTime appliedAt;
    private LocalDateTime auditedAt;
    private LocalDateTime refundedAt;
}
