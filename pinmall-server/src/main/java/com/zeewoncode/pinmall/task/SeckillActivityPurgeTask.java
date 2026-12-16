package com.zeewoncode.pinmall.task;

import com.zeewoncode.pinmall.config.SeckillProperties;
import com.zeewoncode.pinmall.entity.SeckillActivity;
import com.zeewoncode.pinmall.lock.LockExecutor;
import com.zeewoncode.pinmall.lock.LockKeys;
import com.zeewoncode.pinmall.mapper.SeckillActivityMapper;
import com.zeewoncode.pinmall.mapper.SeckillSkuMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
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

    /** 每批清理的活动数量 */
    private static final int BATCH_SIZE = 200;

    /** 秒杀活动数据访问 */
    private final SeckillActivityMapper activityMapper;
    /** 秒杀商品数据访问 */
    private final SeckillSkuMapper seckillSkuMapper;
    /** 秒杀配置项 */
    private final SeckillProperties properties;
    /** 分布式锁执行器 */
    private final LockExecutor lockExecutor;

    /** 确认收货后的售后期限（天），超过后订单不再需要秒杀活动记录用于退款回补 */
    @Value("${app.order.after-sale-days:7}")
    private int afterSaleDays;

    /**
     * 定时物理删除满足清理条件的秒杀活动。
     * 条件是关联成功订单均已取消 / 关闭或已完成且超过售后期限，且活动结束超过保留天数；
     * 通过分布式锁保证同一时刻只有一个节点执行。
     */
    @Scheduled(cron = "${app.seckill.purge-cron:0 30 3 * * ?}")
    public void purgeDeleted() {
        int retentionDays = Math.max(0, properties.getPurgeRetentionDays());
        int afterSale = Math.max(0, afterSaleDays);
        lockExecutor.tryRun(
                LockKeys.task("seckill-activity-purge"),
                0,
                10 * 60_000L,
                () -> {
                    for (SeckillActivity activity
                            : activityMapper.selectPurgeable(retentionDays, afterSale, BATCH_SIZE)) {
                        purge(activity);
                    }
                });
    }

    /**
     * 物理删除单个秒杀活动：先删活动下的秒杀 SKU，再删活动本身。
     * 单个活动删除失败只记录日志，不影响同批其他活动。
     *
     * @param activity 待清理的秒杀活动
     */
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
