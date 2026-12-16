package com.zeewoncode.pinmall.buyer.service.impl;

import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.constant.NotificationType;
import com.zeewoncode.pinmall.entity.Order;
import com.zeewoncode.pinmall.entity.OrderItem;
import com.zeewoncode.pinmall.entity.Shipment;
import com.zeewoncode.pinmall.entity.ShipmentTrack;
import com.zeewoncode.pinmall.entity.Spu;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.buyer.service.OrderReceiveService;
import com.zeewoncode.pinmall.mapper.OrderMapper;
import com.zeewoncode.pinmall.mapper.RefundMapper;
import com.zeewoncode.pinmall.mapper.ShipmentMapper;
import com.zeewoncode.pinmall.mapper.SpuMapper;
import com.zeewoncode.pinmall.task.PushNotificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 确认收货服务：买家手动确认或系统超时自动确认，负责更新物流与订单状态、回补销量并通知买家
 */
@Service
@Slf4j
public class OrderReceiveServiceImpl implements OrderReceiveService {

    /** 订单数据访问 */
    @Autowired
    private OrderMapper orderMapper;
    /** 物流单数据访问 */
    @Autowired
    private ShipmentMapper shipmentMapper;
    /** 商品 SPU 数据访问 */
    @Autowired
    private SpuMapper spuMapper;
    /** 退款单数据访问 */
    @Autowired
    private RefundMapper refundMapper;
    /** 站内消息推送服务 */
    @Autowired
    private PushNotificationService pushNotificationService;

    /**
     * 确认收货
     * <p>业务规则：仅待收货（status=2）且存在物流记录的订单可签收；物流状态更新影响行数为 0
     * 说明已签收或状态不匹配，直接返回（幂等，不报错）；签收成功后订单流转为已完成，
     * 并按扣减退款数量后的实际数量回补商品销量，最后推送站内通知</p>
     *
     * @param orderId 订单 ID
     * @param auto    true=系统超时自动确认，false=买家手动确认（影响物流轨迹与通知文案）
     */
    @Override
    @Transactional
    public void receive(Long orderId, boolean auto) {
        Order order = orderMapper.selectOrderById(orderId);
        if (order == null || order.getStatus() == 3) {
            return;
        }
        if (order.getStatus() != 2) {
            return;
        }

        Shipment shipment = shipmentMapper.selectShipmentByOrderId(orderId);
        if (shipment == null) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        // 只有已发货/配送中的物流才能签收，重复执行时返回0直接结束
        if (shipmentMapper.updateShipmentStatusByOrderId(shipment.getId(), 3, now) != 1) {
            return;
        }

        String desc = auto ? "超时未操作，系统自动确认收货" : "快件已签收，感谢使用";
        shipmentMapper.insertTrackIgnore(ShipmentTrack.builder()
                .shipmentId(shipment.getId())
                .status(4)
                .description(desc)
                .happenedAt(now)
                .build());

        if (orderMapper.markCompleted(orderId, now) != 1) {
            throw new BaseException(ErrorCode.ORDER_STATUS_ERROR);
        }

        List<OrderItem> orderItems = orderMapper.selectItemsByOrderId(orderId);
        for (OrderItem orderItem : orderItems) {
            Integer refunded = refundMapper.selectRefundedQuantityByOrderItem(orderItem.getId());
            int remaining = orderItem.getQuantity() - (refunded == null ? 0 : refunded);
            if (remaining <= 0) {
                continue;
            }
            Spu spu = spuMapper.getSpuById(orderItem.getSpuId());
            if (spu != null) {
                spu.setSales(spu.getSales() + remaining);
                spuMapper.update(spu);
            }
        }

        try {
            String content = auto
                    ? "超时未操作，系统已自动确认收货"
                    : "您已确认收货，感谢使用";
            pushNotificationService.send(
                    order.getUserId(),
                    NotificationType.ORDER.getType(),
                    "订单已完成",
                    content,
                    NotificationType.ORDER.getBizType(),
                    orderId);
        } catch (Exception e) {
            log.warn("发送确认收货通知失败: orderId={}", orderId, e);
        }
    }
}
