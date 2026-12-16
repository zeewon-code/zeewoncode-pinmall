package com.zeewoncode.pinmall.task;

import com.zeewoncode.pinmall.lock.LockKeys;
import com.zeewoncode.pinmall.entity.Order;
import com.zeewoncode.pinmall.lock.LockExecutor;
import com.zeewoncode.pinmall.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 超时未支付订单扫描任务：定时捞出超过支付时限仍待付款的订单，逐单关闭。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderTimeoutTask {

    /** 每批扫描的订单数量 */
    private static final int BATCH_SIZE = 200;
    /** 待付款超时时间（分钟） */
    private static final long PAY_TIMEOUT_MINUTES = 15;

    /** 订单数据访问 */
    private final OrderMapper orderMapper;
    /** 订单超时关闭服务 */
    private final OrderTimeoutService orderTimeoutService;
    /** 分布式锁执行器 */
    private final LockExecutor lockExecutor;

    /**
     * 定时扫描支付超时的订单并按批关闭。
     * 以「当前时间减支付时限」为截止点取候选订单，通过分布式锁避免多实例重复执行；
     * 单笔关闭失败只记录日志，不中断整批处理。
     */
    @Scheduled(fixedDelay = 60_000)
    public void closeTimeoutOrders() {
        lockExecutor.tryRun(
                LockKeys.task("order-timeout"),
                0,                 // 不等待
                5 * 60_000L,       // 租期 5 分钟，要大于任务最长执行时间
                () -> {
                    LocalDateTime deadline = LocalDateTime.now().minusMinutes(PAY_TIMEOUT_MINUTES);
                    List<Order> orders = orderMapper.selectTimeoutOrders(deadline, BATCH_SIZE);
                    for (Order order : orders) {
                        try {
                            orderTimeoutService.closeOne(order.getId());
                        } catch (Exception e) {
                            log.error("关闭超时订单失败: orderId={}", order.getId(), e);
                        }
                    }
                });
    }
}
