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

@Slf4j
@Component
@RequiredArgsConstructor
public class GrouponExpireTask {

    private static final int BATCH_SIZE = 100;

    private final GrouponMapper grouponMapper;
    private final GrouponExpireService grouponExpireService;
    private final LockExecutor lockExecutor;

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
