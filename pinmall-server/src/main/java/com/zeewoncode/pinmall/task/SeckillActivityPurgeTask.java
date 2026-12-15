package com.zeewoncode.pinmall.task;

import com.zeewoncode.pinmall.config.SeckillProperties;
import com.zeewoncode.pinmall.entity.SeckillActivity;
import com.zeewoncode.pinmall.lock.LockExecutor;
import com.zeewoncode.pinmall.lock.LockKeys;
import com.zeewoncode.pinmall.mapper.SeckillActivityMapper;
import com.zeewoncode.pinmall.mapper.SeckillSkuMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 清理商家已删除的秒杀活动。
 * 删除时只打逻辑删除标记，避免影响历史订单退款；等关联订单全部结清且超过保留期后再物理删除。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeckillActivityPurgeTask {

    private static final int BATCH_SIZE = 200;

    private final SeckillActivityMapper activityMapper;
    private final SeckillSkuMapper seckillSkuMapper;
    private final SeckillProperties properties;
    private final LockExecutor lockExecutor;

    @Scheduled(cron = "${app.seckill.purge-cron:0 30 3 * * ?}")
    public void purgeDeleted() {
        int retentionDays = Math.max(0, properties.getPurgeRetentionDays());
        lockExecutor.tryRun(
                LockKeys.task("seckill-activity-purge"),
                0,
                10 * 60_000L,
                () -> {
                    for (SeckillActivity activity
                            : activityMapper.selectPurgeable(retentionDays, BATCH_SIZE)) {
                        purge(activity);
                    }
                });
    }

    private void purge(SeckillActivity activity) {
        try {
            seckillSkuMapper.deleteByActivityId(activity.getId());
            activityMapper.deleteById(activity.getId());
            log.info("清理已删除的秒杀活动: activityId={}, title={}, endTime={}",
                    activity.getId(), activity.getTitle(), activity.getEndTime());
        } catch (Exception e) {
            log.error("清理已删除的秒杀活动失败: activityId={}", activity.getId(), e);
        }
    }
}
