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

/**
 * 退款单展示对象
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundVO implements Serializable {

    /** 退款单 ID */
    private Long refundId;
    /** 退款单号 */
    private String refundNo;
    /** 关联订单 ID */
    private Long orderId;
    /** 关联订单编号 */
    private String orderNo;
    private BigDecimal amount; //退款金额，两位小数
    private Integer status; //0待商家处理 1退款中 2退款成功 3商家拒绝 4用户撤销
    /** 退款状态文案 */
    private String statusText;
    private Integer reasonType; //1不想要了 2信息填错 3商品缺货 4其他
    /** 退款原因描述 */
    private String reasonDesc;
    /** 商家拒绝原因 */
    private String rejectReason;
    private Integer refundType; //1仅退款 2退货退款
    private Integer returnStatus; //0无需退货 1待买家寄回 2买家已寄回 3商家已收货
    /** 退货状态文案 */
    private String returnStatusText;
    /** 退货快递公司 */
    private String returnCarrier;
    /** 退货运单号 */
    private String returnTrackingNo;
    /** 买家寄回时间 */
    private LocalDateTime returnShippedAt;
    /** 退货收件人 */
    private String returnReceiver;
    /** 退货收件人电话 */
    private String returnPhone;
    /** 退货收件地址 */
    private String returnAddress;
    /** 商家收货时间 */
    private LocalDateTime receivedAt;
    /** 退款商品明细列表 */
    private List<RefundItem> items;
    /** 申请退款时间 */
    private LocalDateTime appliedAt;
    /** 商家审核时间 */
    private LocalDateTime auditedAt;
    /** 退款完成时间 */
    private LocalDateTime refundedAt;
}
