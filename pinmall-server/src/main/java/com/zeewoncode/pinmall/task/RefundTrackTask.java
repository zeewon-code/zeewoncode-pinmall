package com.zeewoncode.pinmall.task;

import com.zeewoncode.pinmall.entity.Refund;
import com.zeewoncode.pinmall.entity.RefundTrack;
import com.zeewoncode.pinmall.lock.LockExecutor;
import com.zeewoncode.pinmall.lock.LockKeys;
import com.zeewoncode.pinmall.mapper.RefundMapper;
import com.zeewoncode.pinmall.mapper.RefundTrackMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 退货物流轨迹：买家寄回后模拟运输节点，供买家和商家查看
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RefundTrackTask {

    private final RefundMapper refundMapper;
    private final RefundTrackMapper refundTrackMapper;
    private final LockExecutor lockExecutor;

    /**
     * 每 30 秒推进一次退货物流节点：
     * 寄出 1 分钟后运输中，寄出 2 分钟后派送中
     */
    @Scheduled(fixedDelay = 30_000)
    public void advanceReturnTracks() {
        lockExecutor.tryRun(
                LockKeys.task("refund-return-track"),
                0,
                5 * 60_000L,
                () -> {
                    LocalDateTime now = LocalDateTime.now();
                    for (Refund refund : refundMapper.selectReturnTracking()) {
                        LocalDateTime shippedAt = refund.getReturnShippedAt();
                        if (shippedAt == null) {
                            continue;
                        }
                        if (!shippedAt.plusMinutes(1).isAfter(now)) {
                            insertTrack(refund, 2, "退货包裹运输中，已到达【广州转运中心】",
                                    shippedAt.plusMinutes(1));
                        }
                        if (!shippedAt.plusMinutes(2).isAfter(now)) {
                            insertTrack(refund, 3, "退货包裹正在派送中，请商家注意查收",
                                    shippedAt.plusMinutes(2));
                        }
                    }
                });
    }

    private void insertTrack(Refund refund, int status, String description, LocalDateTime happenedAt) {
        try {
            int inserted = refundTrackMapper.insertIgnore(RefundTrack.builder()
                    .refundId(refund.getId())
                    .status(status)
                    .description(description)
                    .happenedAt(happenedAt)
                    .build());
            if (inserted > 0) {
                log.info("退货物流轨迹新增: refundId={}, status={}", refund.getId(), status);
            }
        } catch (Exception e) {
            log.warn("退货物流轨迹写入失败: refundId={}, status={}", refund.getId(), status, e);
        }
    }
}
