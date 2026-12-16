package com.zeewoncode.pinmall.entity;

import com.zeewoncode.pinmall.vo.OrderItemVO;
import com.zeewoncode.pinmall.vo.ShipVO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单详情实体，对应 order_detail 表
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderDetail implements Serializable {

    /** 主键 ID */
    private Long id;
    /** 订单号 */
    private String orderNo;
    /** 订单状态：0 待付款 1 待发货 2 待收货 3 已完成 4 已取消 5 已关闭 */
    private Integer status;
    /** 订单状态文本 */
    private String statusText;
    /** 确认收货时间 */
    private LocalDateTime completedAt;
    /** 售后截止时间（仅已完成订单返回） */
    private LocalDateTime afterSaleDeadline;
    /** 是否已超过售后期限（仅已完成订单返回） */
    private Boolean afterSaleExpired;
    /** 是否已评价 */
    private Boolean reviewed;
    /** 创建时间 */
    private String createAt;
    /** 商品总金额（元） */
    private BigDecimal totalAmount;
    /** 优惠金额（元） */
    private BigDecimal discountAmount;
    /** 运费（元） */
    private BigDecimal shippingFee;
    /** 应付金额（元） */
    private BigDecimal payableAmount;
    /** 收货人信息 */
    private Receiver receiver;
    /** 订单商品明细列表 */
    private List<OrderItemVO> items;
    /** 物流信息 */
    private ShipVO shipVO;
}
