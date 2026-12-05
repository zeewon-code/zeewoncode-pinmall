package com.zeewoncode.pinmall.task;

import com.zeewoncode.pinmall.lock.LockKeys;
import com.zeewoncode.pinmall.entity.Order;
import com.zeewoncode.pinmall.buyer.service.OrderReceiveService;
import com.zeewoncode.pinmall.lock.LockExecutor;
import com.zeewoncode.pinmall.mapper.OrderMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 超时自动确认收货。
 * 发货后超过配置天数仍未操作的订单，自动完成并累加销量。
 */
@Slf4j
@Component
public class AutoReceiveTask {

    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private OrderReceiveService orderReceiveService;
    @Autowired
    private LockExecutor lockExecutor;

    @Value("${app.order.auto-receive-days:7}")
    private int autoReceiveDays;

    @Value("${app.order.auto-receive-batch-size:100}")
    private int batchSize;

    @Scheduled(fixedDelay = 60_000)
    public void autoReceive() {
        lockExecutor.tryRun(
                LockKeys.task("auto-receive"),
                0,                 // 不等待
                5 * 60_000L,       // 租期 5 分钟，要大于任务最长执行时间
                () -> {
                    LocalDateTime deadline = LocalDateTime.now().minusDays(autoReceiveDays);
                    List<Order> orders = orderMapper.selectAutoReceiveOrders(deadline, batchSize);
                    for (Order order : orders) {
                        try {
                            orderReceiveService.receive(order.getId(), true);
                        } catch (Exception e) {
                            log.warn("自动确认收货失败: orderId={}", order.getId(), e);
                        }
                    }
                    if (!orders.isEmpty()) {
                        log.info("自动确认收货扫描完成: 候选{}单", orders.size());
                    }
                });
    }
}
