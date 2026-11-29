package com.zeewoncode.vo;

import lombok.Builder;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
public class RefundVO implements Serializable {

    private Long refundId;
    private String refundNo;
    private Long orderId;
    private String orderNo;
    private BigDecimal amount; //退款金额，两位小数
    private Integer status; //0待商家处理 1退款中 2退款成功 3商家拒绝 4用户撤销
    private String statusText;
    private Integer reasonType; //1不想要了 2信息填错 3商品缺货 4其他
    private String reasonDesc;
    private String rejectReason;
    private LocalDateTime appliedAt;
    private LocalDateTime auditedAt;
    private LocalDateTime refundedAt;
}
