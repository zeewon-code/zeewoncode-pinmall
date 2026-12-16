package com.zeewoncode.pinmall.task;

import com.zeewoncode.pinmall.constant.NotificationType;
import com.zeewoncode.pinmall.entity.GrouponInstance;
import com.zeewoncode.pinmall.entity.Order;
import com.zeewoncode.pinmall.entity.OrderItem;
import com.zeewoncode.pinmall.entity.UserCoupon;
import com.zeewoncode.pinmall.mapper.*;
import com.zeewoncode.pinmall.support.BalanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 拼团到期处理：过期实例按满员补记成团或整团失败，失败时回滚库存、退款、退券。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GrouponExpireService {

    /** 拼团数据访问 */
    private final GrouponMapper grouponMapper;
    /** 订单数据访问 */
    private final OrderMapper orderMapper;
    /** 商品 SKU 数据访问 */
    private final SkuMapper skuMapper;
    /** 优惠券数据访问 */
    private final CouponMapper couponMapper;
    /** 支付数据访问 */
    private final PaymentMapper paymentMapper;
    /** 余额变动服务 */
    private final BalanceService balanceService;
    /** 站内消息推送服务 */
    private final PushNotificationService pushNotificationService;


    /**
     * 处理单个到期的拼团实例。
     * 实例已结束或尚未到期时直接跳过；到期时若已达目标人数则补记为成团，否则整团置为失败。
     *
     * @param instanceId 拼团实例 ID
     */
    @Transactional
    public void expireOne(Long instanceId) {
        GrouponInstance instance = grouponMapper.selectGrouponInstanceById(instanceId);
        if (instance == null || instance.getStatus() != 0
                || instance.getExpireAt().isAfter(LocalDateTime.now())) {
            return;
        }

        // 满员：补记成团
        if (instance.getCurrentCount() >= instance.getTargetCount()) {
            grouponMapper.closeInstance(instanceId, 1);
            log.info("拼团成团: instanceId={}", instanceId);
            return;
        }

        // 未满员：整团失败
        failInstance(instanceId);
    }


    /**
     * 让整个拼团失败：实例置 2，取消团内所有订单，处理库存/退款/优惠券
     * 可由「拼团过期」和「团长订单超时」两个入口调用
     */
    @Transactional
    public void failInstance(Long instanceId) {
        GrouponInstance instance = grouponMapper.selectGrouponInstanceById(instanceId);

        // 不存在或已经处理过（已成团/已失败/已取消）直接返回
        if (instance == null || instance.getStatus() != 0) {
            return;
        }

        List<Order> orders = orderMapper.selectOrdersByInstanceIdAndStatus(instanceId, 6);
        for (Order order : orders) {
            Long orderUserId = order.getUserId();
            try {
                pushNotificationService.send(
                        orderUserId,
                        NotificationType.GROUPON.getType(),
                        "拼团失败",
                        "退款将原路返回",
                        NotificationType.GROUPON.getBizType(),
                        instanceId);
            } catch (Exception e) {
                log.warn("发送站内订单消息失败: userId={}", orderUserId, e);
            }
        }
        // 条件更新 0 -> 2，保证只处理一次
        if (grouponMapper.closeInstance(instanceId, 2) != 1) {
            return;
        }

        for (Order order : orderMapper.selectGrouponOrders(instanceId)) {
            // 条件取消：只有 待付款/待发货 的订单才处理
            if (orderMapper.cancelGrouponOrder(order.getId()) != 1) {
                continue;
            }
            handleOrder(order);
        }

        log.info("拼团失败: instanceId={}, current={}/{}",
                instanceId, instance.getCurrentCount(), instance.getTargetCount());


    }

    /**
     * 团长主动取消拼团：实例置为已取消，已支付订单退款，未支付订单释放库存
     */
    @Transactional
    public void cancelInstance(Long instanceId) {
        GrouponInstance instance = grouponMapper.selectGrouponInstanceById(instanceId);
        if (instance == null || instance.getStatus() != 0) {
            return;
        }
        List<Order> paidOrders = orderMapper.selectOrdersByInstanceIdAndStatus(instanceId, 6);
        if (grouponMapper.closeInstance(instanceId, 3) != 1) {
            return;
        }
        for (Order order : orderMapper.selectGrouponOrders(instanceId)) {
            if (orderMapper.cancelGrouponOrder(order.getId()) != 1) {
                continue;
            }
            handleOrder(order);
        }
        for (Order order : paidOrders) {
            try {
                pushNotificationService.send(
                        order.getUserId(),
                        NotificationType.GROUPON.getType(),
                        "拼团已取消",
                        "退款将原路返回",
                        NotificationType.GROUPON.getBizType(),
                        instanceId);
            } catch (Exception e) {
                log.warn("发送拼团取消通知失败: userId={}", order.getUserId(), e);
            }
        }
        log.info("拼团已取消: instanceId={}", instanceId);
    }

    /**
     * 订单级善后：拼团失败或取消后，对单个订单回滚库存、发起退款并退还优惠券。
     * 未支付订单只需释放预占库存；已支付订单的库存已真实扣减，需要加回并原路退款。
     *
     * @param order 需要善后的拼团订单
     */
    private void handleOrder(Order order) {
        List<OrderItem> items = orderMapper.selectItemsByOrderId(order.getId());
        for (OrderItem item : items) {
            if (order.getStatus() == 0) {
                // 未支付：只释放预占
                skuMapper.releaseLockStock(item.getSkuId(), item.getQuantity());
            } else {
                // 已支付：库存已真实扣减，需要加回来
                skuMapper.restoreStock(item.getSkuId(), item.getQuantity());
            }
        }

        if (order.getStatus() == 1 || order.getStatus() == 6) {
            paymentMapper.refundByOrderId(order.getId());
            // 余额支付的订单，拼团失败后原路退回账户余额并记录流水
            balanceService.add(order.getUserId(), order.getPayableAmount(),
                    BalanceService.TYPE_GROUPON_REFUND, BalanceService.BIZ_GROUPON,
                    order.getGrouponInstanceId(), "拼团失败退款");
        }

        if (order.getDiscountAmount() != null
                && order.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
            couponMapper.updateUserCouponStatusAndUsedAt(UserCoupon.builder()
                    .userId(order.getUserId())
                    .orderId(order.getId())
                    .status(0)
                    .usedAt(null)
                    .build());
        }
    }
}
