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

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderTimeoutTask {

    private static final int BATCH_SIZE = 200;
    private static final long PAY_TIMEOUT_MINUTES = 15;

    private final OrderMapper orderMapper;
    private final OrderTimeoutService orderTimeoutService;
    private final LockExecutor lockExecutor;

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
