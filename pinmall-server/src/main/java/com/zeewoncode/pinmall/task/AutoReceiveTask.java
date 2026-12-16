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

    /** 订单数据访问 */
    @Autowired
    private OrderMapper orderMapper;
    /** 确认收货服务 */
    @Autowired
    private OrderReceiveService orderReceiveService;
    /** 分布式锁执行器 */
    @Autowired
    private LockExecutor lockExecutor;

    /** 自动确认收货天数 */
    @Value("${app.order.auto-receive-days:7}")
    private int autoReceiveDays;

    /** 每批扫描的订单数量 */
    @Value("${app.order.auto-receive-batch-size:100}")
    private int batchSize;

    /**
     * 定时扫描已发货且超过配置天数仍未确认收货的订单，逐单自动确认收货。
     * 通过分布式锁保证多实例下同一时刻只有一个节点执行；单笔失败只记录日志，不中断整批。
     */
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
