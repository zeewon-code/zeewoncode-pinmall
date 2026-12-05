package com.zeewoncode.pinmall.task;

import com.zeewoncode.pinmall.lock.LockKeys;
import com.zeewoncode.pinmall.lock.LockExecutor;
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
    private final LockExecutor lockExecutor;

    /** 每天 10:00 执行 */
    @Scheduled(cron = "0 0 10 * * ?")
    public void run() {
        lockExecutor.tryRun(
                LockKeys.task("coupon-expire"),
                0,                  // 不等待，抢不到直接跳过
                10 * 60_000L,       // 租期 10 分钟
                () -> {
                    int expired = couponExpireService.markExpired();
                    int notified = couponExpireService.notifyExpiring(BATCH_SIZE);
                    log.info("优惠券过期任务完成: 标记过期={}, 发送提醒={}", expired, notified);
                });
    }
}
