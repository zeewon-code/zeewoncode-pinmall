package com.zeewoncode.pinmall.buyer.service;

import com.zeewoncode.pinmall.dto.RefundApplyDTO;
import com.zeewoncode.pinmall.dto.RefundReturnShipDTO;
import com.zeewoncode.pinmall.entity.*;
import com.zeewoncode.pinmall.dto.OrderCreateDTO;
import com.zeewoncode.pinmall.dto.OrderPreviewDTO;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.*;

import java.util.List;

/**
 * 买家订单业务接口
 */
public interface OrderService {

    /**
     * 创建订单（按店铺拆单）
     * @param req
     * @param userId
     * @return
     */
    OrderCreateBatchVO createOrder(OrderCreateDTO req, Long userId);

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
     * 批量支付订单（一次结算拆出的多个子订单）
     * @param orderIds
     * @param userId
     * @return
     */
    PayBatchVO payBatch(List<Long> orderIds, Long userId);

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

    /**
     * 买家填写退货物流
     * @param refundId 退款单id
     * @param dto 退货快递信息
     * @param userId 买家id
     */
    void submitReturnShipment(Long refundId, RefundReturnShipDTO dto, Long userId);

    /**
     * 查询退款单的退货物流轨迹
     * @param refundId 退款单id
     * @param userId 买家id
     * @return
     */
    List<RefundTrack> getRefundTracks(Long refundId, Long userId);
}
