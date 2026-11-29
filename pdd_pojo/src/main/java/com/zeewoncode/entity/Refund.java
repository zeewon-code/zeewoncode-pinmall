package com.zeewoncode.entity;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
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
    private LocalDateTime appliedAt;
    private LocalDateTime auditedAt;
    private LocalDateTime refundedAt;
}
