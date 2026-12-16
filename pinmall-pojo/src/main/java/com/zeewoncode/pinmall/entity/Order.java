package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;


import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单实体，对应 orders 表
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Order implements Serializable {

    /** 主键 ID */
    private Long id;
    /** 订单号 */
    private String orderNo;
    /** 用户 ID */
    private Long userId;
    /** 商家 ID */
    private Long merchantId;
    /** 收货地址 ID */
    private Long addressId;
    /** 收货人姓名 */
    private String receiverName;
    /** 收货人手机号 */
    private String receiverPhone;
    /** 收货人详细地址 */
    private String receiverAddress;
    /** 商品总金额（元） */
    private BigDecimal totalAmount;
    /** 优惠金额（元） */
    private BigDecimal discountAmount;
    /** 运费（元） */
    private BigDecimal shippingFee;
    /** 应付金额（元） */
    private BigDecimal payableAmount;
    /** 支付记录 ID */
    private Long paymentId;
    /** 拼团实例 ID */
    private Long grouponInstanceId;
    /** 订单状态：0 待付款 1 待发货 2 待收货 3 已完成 4 已取消 5 已关闭 */
    private Integer status;
    /** 取消类型 */
    private Integer cancelType;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 支付时间 */
    private LocalDateTime paidAt;
    /** 完成时间 */
    private LocalDateTime completedAt;
    /** 更新时间 */
    private LocalDateTime updateAt;


}
