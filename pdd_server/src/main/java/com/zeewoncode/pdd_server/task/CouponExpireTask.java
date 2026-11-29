package com.zeewoncode.pdd_server.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class CouponExpireTask {

    private static final int BATCH_SIZE = 500;

    private final CouponExpireService couponExpireService;

    /** 每天 10:00 执行 */
    @Scheduled(cron = "0 0 10 * * ?")
    public void run() {
        int expired = couponExpireService.markExpired();
        int notified = couponExpireService.notifyExpiring(BATCH_SIZE);
        log.info("优惠券过期任务完成: 标记过期={}, 发送提醒={}", expired, notified);
    }
}
