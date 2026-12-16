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
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * 超时未支付订单关闭：释放库存、回退优惠券、处理拼团关系并通知买家。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderTimeoutService {

    /** 订单数据访问 */
    private final OrderMapper orderMapper;
    /** 商品 SKU 数据访问 */
    private final SkuMapper skuMapper;
    /** 优惠券数据访问 */
    private final CouponMapper couponMapper;
    /** 拼团数据访问 */
    private final GrouponMapper grouponMapper;
    /** 拼团到期处理服务 */
    private final GrouponExpireService grouponExpireService;
    /** 站内消息推送服务 */
    private final PushNotificationService pushNotificationService;
    /** 秒杀订单库存回补钩子 */
    private final SeckillOrderHook seckillOrderHook;


    // 使用独立事务：支付接口发现订单超时后会调用本方法并随后抛业务异常，
    // 若与调用方共用事务会被回滚，导致预占库存、秒杀库存与购买资格、优惠券泄漏
    @Transactional(propagation = Propagation.REQUIRES_NEW)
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

    /**
     * 判断当前订单是否为「进行中拼团的团长未支付订单」。
     * 团长超时会导致整团无法成团，因此需要走整团失败逻辑而不是只关闭本单；
     * 普通订单、团员订单以及非进行中的拼团均返回 false。
     *
     * @param order 待判断的订单
     * @return true 表示该订单是进行中拼团的团长订单，需整团失败处理
     */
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
