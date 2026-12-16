package com.zeewoncode.pinmall.task;

import com.zeewoncode.pinmall.lock.LockKeys;
import com.zeewoncode.pinmall.entity.GrouponInstance;
import com.zeewoncode.pinmall.lock.LockExecutor;
import com.zeewoncode.pinmall.mapper.GrouponMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 拼团到期扫描任务：定时捞出已过截止时间且仍在进行中的拼团实例，逐个交给业务层处理。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GrouponExpireTask {

    /** 每批扫描的拼团实例数量 */
    private static final int BATCH_SIZE = 100;

    /** 拼团数据访问 */
    private final GrouponMapper grouponMapper;
    /** 拼团到期处理服务 */
    private final GrouponExpireService grouponExpireService;
    /** 分布式锁执行器 */
    private final LockExecutor lockExecutor;

    /**
     * 定时扫描到期的拼团实例并逐个处理。
     * 通过分布式锁避免多实例重复执行；单条处理异常只记录日志，不影响后续实例。
     */
    @Scheduled(fixedDelay = 60_000)
    public void expireGroupons() {
        lockExecutor.tryRun(
                LockKeys.task("groupon-expire"),
                0,                 // 不等待
                5 * 60_000L,       // 租期 5 分钟，要大于任务最长执行时间
                () -> {
                    List<GrouponInstance> list =
                            grouponMapper.selectExpiredInstances(LocalDateTime.now(), BATCH_SIZE);
                    for (GrouponInstance instance : list) {
                        try {
                            grouponExpireService.expireOne(instance.getId());
                        } catch (Exception e) {
                            log.error("拼团过期处理失败: instanceId={}", instance.getId(), e);
                        }
                    }
                });
    }
}
