package com.zeewoncode.pinmall.task;

import com.zeewoncode.pinmall.constant.NotificationType;
import com.zeewoncode.pinmall.entity.GrouponInstance;
import com.zeewoncode.pinmall.entity.Order;
import com.zeewoncode.pinmall.entity.OrderItem;
import com.zeewoncode.pinmall.entity.UserCoupon;
import com.zeewoncode.pinmall.mapper.CouponMapper;
import com.zeewoncode.pinmall.mapper.GrouponMapper;
import com.zeewoncode.pinmall.mapper.OrderMapper;
import com.zeewoncode.pinmall.mapper.SkuMapper;
import com.zeewoncode.pinmall.support.SeckillOrderHook;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderTimeoutService {

    private final OrderMapper orderMapper;
    private final SkuMapper skuMapper;
    private final CouponMapper couponMapper;
    private final GrouponMapper grouponMapper;
    private final GrouponExpireService grouponExpireService;
    private final PushNotificationService pushNotificationService;
    private final SeckillOrderHook seckillOrderHook;


    @Transactional
    public void closeOne(Long orderId) {
        Order order = orderMapper.selectOrderById(orderId);
        if (order == null || order.getStatus() != 0) {
            return;
        }

        // 团长超时：整团失败，交给 failInstance 统一处理
        if (isLeaderTimeout(order)) {
            grouponExpireService.failInstance(order.getGrouponInstanceId());
            return;
        }

        // 普通订单/团员订单：只关自己
        if (orderMapper.closeTimeoutOrder(orderId) != 1) {
            return;
        }

        // 2. 释放预占库存
        for (OrderItem item : orderMapper.selectItemsByOrderId(orderId)) {
            skuMapper.releaseLockStock(item.getSkuId(), item.getQuantity());
        }

        // 2.1 秒杀订单：回补秒杀库存（seckill_sku + Redis）
        seckillOrderHook.restoreIfSeckill(orderId);

        // 3. 回退优惠券
        if (order.getDiscountAmount() != null
                && order.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
            couponMapper.updateUserCouponStatusAndUsedAt(UserCoupon.builder()
                    .userId(order.getUserId())
                    .orderId(orderId)
                    .status(0)
                    .usedAt(null)
                    .build());
        }

        // 4. 团长未支付超时：关闭待支付拼团实例；团员未支付不占名额
        if (order.getGrouponInstanceId() != null) {
            GrouponInstance instance =
                    grouponMapper.selectGrouponInstanceById(order.getGrouponInstanceId());
            if (instance != null && instance.getStatus() == 4
                    && instance.getLeaderUserId().equals(order.getUserId())) {
                grouponMapper.closePendingInstance(instance.getId());
            }
        }

        log.info("超时关闭订单: orderId={}", orderId);
        try {
            pushNotificationService.send(
                    order.getUserId(),
                    NotificationType.ORDER.getType(),
                    "订单已关闭",
                    "超时未支付，库存已释放",
                    NotificationType.ORDER.getBizType(),
                    orderId);
        } catch (Exception e) {
            log.warn("发送站内订单消息失败: userId={}", order.getUserId(), e);
        }
    }

    private boolean isLeaderTimeout(Order order) {
        if (order.getGrouponInstanceId() == null) {
            return false;
        }
        GrouponInstance instance =
                grouponMapper.selectGrouponInstanceById(order.getGrouponInstanceId());
        return instance != null
                && instance.getStatus() == 0
                && instance.getLeaderUserId().equals(order.getUserId());
    }
}
