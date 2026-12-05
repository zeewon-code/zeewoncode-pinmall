package com.zeewoncode.pinmall.task;

import com.zeewoncode.pinmall.lock.LockKeys;
import com.zeewoncode.pinmall.constant.NotificationType;
import com.zeewoncode.pinmall.entity.Order;
import com.zeewoncode.pinmall.entity.Shipment;
import com.zeewoncode.pinmall.entity.ShipmentTrack;
import com.zeewoncode.pinmall.lock.LockExecutor;
import com.zeewoncode.pinmall.mapper.OrderMapper;
import com.zeewoncode.pinmall.mapper.ShipmentMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Component
@RequiredArgsConstructor
public class ShipmentTrackTask {

    @Autowired
    private ShipmentMapper shipmentMapper;
    @Autowired
    private PushNotificationService pushNotificationService;
    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private LockExecutor lockExecutor;


    /** 发货 1 分钟后：运输中 */
    @Scheduled(fixedDelay = 30_000)
    @Transactional
    public void markInTransit() {
        lockExecutor.tryRun(
                LockKeys.task("shipment-in-transit"),
                0,                 // 不等待
                5 * 60_000L,       // 租期 5 分钟，要大于任务最长执行时间
                () -> {
                    LocalDateTime now = LocalDateTime.now();
                    for (Shipment shipment : shipmentMapper.selectTracking()) {
                        if (shipment.getShippedAt().plusMinutes(1).isAfter(now)) {
                            continue;
                        }
                        addTrack(shipment, 2, "快件运输中，已到达【广州转运中心】", now);
                    }
                });
    }

    /** 发货 2 分钟后：派送中 */
    @Scheduled(fixedDelay = 30_000)
    @Transactional
    public void markDelivering() {
        lockExecutor.tryRun(
                LockKeys.task("shipment-delivering"),
                0,                 // 不等待
                5 * 60_000L,       // 租期 5 分钟，要大于任务最长执行时间
                () -> {
                    LocalDateTime now = LocalDateTime.now();
                    for (Shipment shipment : shipmentMapper.selectTracking()) {
                        if (shipment.getShippedAt().plusMinutes(2).isAfter(now)) {
                            continue;
                        }
                        addTrack(shipment, 3, "快件正在派送中，请保持电话畅通", now);
                    }
                });
    }

    @Transactional
    public void addTrack(Shipment shipment, int stage, String desc, LocalDateTime now) {
        int inserted = shipmentMapper.insertTrackIgnore(ShipmentTrack.builder()
                .shipmentId(shipment.getId())
                .status(stage)
                .description(desc)
                .happenedAt(now)
                .build());

        if (inserted > 0) {
            // 运输中、派送中在业务上都属于「配送中」
            shipmentMapper.updateStatusIfLess(shipment.getId(), 2);
            log.info("物流轨迹新增: shipmentId={}, stage={}", shipment.getId(), stage);

            // 只有真正新增轨迹时才发送通知，避免定时任务重复推送
            Long orderId = shipment.getOrderId();
            Order order = orderMapper.selectOrderById(orderId);
            try {
                if (stage == 2) {
                    pushNotificationService.send(order.getUserId(),
                            NotificationType.SHIPMENT.getType(), "物流更新", "您的商品已开始运输，已到达【广州转运中心】",
                            NotificationType.SHIPMENT.getBizType(), shipment.getId());
                } else {
                    pushNotificationService.send(order.getUserId(),
                            NotificationType.SHIPMENT.getType(), "物流更新", "快件正在派送中，请保持电话畅通",
                            NotificationType.SHIPMENT.getBizType(), shipment.getId());
                }
            } catch (Exception e) {
                log.warn("发送站内订单消息失败: userId={}", order.getUserId(), e);
            }
        }
    }
}