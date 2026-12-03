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

@Service
@Slf4j
public class OrderReceiveServiceImpl implements OrderReceiveService {

    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private ShipmentMapper shipmentMapper;
    @Autowired
    private SpuMapper spuMapper;
    @Autowired
    private RefundMapper refundMapper;
    @Autowired
    private PushNotificationService pushNotificationService;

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
