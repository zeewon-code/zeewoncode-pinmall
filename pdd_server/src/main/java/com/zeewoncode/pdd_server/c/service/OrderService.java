package com.zeewoncode.pdd_server.c.service;

import com.zeewoncode.dto.RefundApplyDTO;
import com.zeewoncode.entity.*;
import com.zeewoncode.dto.OrderCreateDTO;
import com.zeewoncode.dto.OrderPreviewDTO;
import com.zeewoncode.result.PageResult;
import com.zeewoncode.vo.*;

public interface OrderService {

    /**
     * 创建订单
     * @param req
     * @param userId
     * @return
     */
    OrderCreateVO createOrder(OrderCreateDTO req, Long userId);

    /**
     * 订单结算预览
     * @param orderPreviewDTO
     * @return
     */
    OrderPreviewVO previewOrder(OrderPreviewDTO orderPreviewDTO);

    /**
     * 取消待付款订单
     * @param orderId
     * @param userId
     */
    void cancelOrderPendingPayMent(Long orderId, Long userId);

    /**
     * 获取订单支付倒计时
     * @param orderId
     * @return
     */
    CountdownVO getCountdown(Long orderId);

    /**
     * 订单支付
     * @param orderId
     * @param userId
     * @return
     */
    PayVO orderPay(Long orderId, Long userId);

    /**
     * 获取订单列表
     * @param status
     * @param page
     * @param size
     * @param userId
     * @return
     */
    PageResult<OrderCard> getOrderList(Integer status, Integer page, Integer size, Long userId);

    /**
     * 获取订单详情
     * @param orderId
     * @param userId
     * @return
     */
    OrderDetail getOrderDetail(Long orderId, Long userId);

    /**
     * 查询订单物流与轨迹
     * @param orderId
     * @param userId
     * @return
     */
    ShipmentVO getShipment(Long orderId, Long userId);

    /**
     * 确认收货
     * @param orderId
     * @param userId
     */
    void receiveOrder(Long orderId, Long userId);

    /**
     * 申请退款
     * @param orderId
     * @param refundApplyDTO
     * @param userId
     * @return
     */
    RefundVO applyRefund(Long orderId, RefundApplyDTO refundApplyDTO, Long userId);

    /**
     * 查询订单退款单
     * @param orderId
     * @param userId
     * @return
     */
    PageResult<RefundVO> getRefunds(Long orderId, Long userId);

    /**
     * 获取我的退款单列表
     * @param page
     * @param size
     * @param status
     * @return
     */
    PageResult<RefundVO> getMyRefundList(Integer page, Integer size, Integer status, Long userId);

    /**
     * 取消退款申请
     * @param refundId
     * @param userId
     */
    void cancelRefundApply(Long refundId, Long userId);
}
