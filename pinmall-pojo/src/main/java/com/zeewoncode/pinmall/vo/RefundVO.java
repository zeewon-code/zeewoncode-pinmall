package com.zeewoncode.pinmall.vo;

import com.zeewoncode.pinmall.entity.RefundItem;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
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
    private Integer refundType; //1仅退款 2退货退款
    private Integer returnStatus; //0无需退货 1待买家寄回 2买家已寄回 3商家已收货
    private String returnStatusText;
    private String returnCarrier;
    private String returnTrackingNo;
    private LocalDateTime returnShippedAt;
    private String returnReceiver;
    private String returnPhone;
    private String returnAddress;
    private LocalDateTime receivedAt;
    private List<RefundItem> items;
    private LocalDateTime appliedAt;
    private LocalDateTime auditedAt;
    private LocalDateTime refundedAt;
}
