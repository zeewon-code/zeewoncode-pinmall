package com.zeewoncode.pinmall.task;

import com.zeewoncode.pinmall.constant.NotificationType;
import com.zeewoncode.pinmall.dto.ExpiringCouponDTO;
import com.zeewoncode.pinmall.mapper.CouponMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;

/**
 * 优惠券过期提醒发送：先抢占提醒标记再写站内消息，保证同一张券只提醒一次。
 */
@Service
@RequiredArgsConstructor
public class CouponExpireNotifier {

    /** 日期时间格式 */
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 优惠券数据访问 */
    private final CouponMapper couponMapper;
    /** 站内消息推送服务 */
    private final PushNotificationService pushNotificationService;

    /**
     * 给单张临期优惠券的持有人发送过期提醒。
     * 先用条件更新抢占提醒标记，只有标记成功的一方才发消息，因此多实例并行或任务重跑不会重复提醒；
     * 提醒标记与消息写入处于同一事务，消息写入失败会一起回滚，便于下次重试。
     *
     * @param dto 待提醒的临期优惠券信息（用户、券名、有效期）
     * @return 本次是否真正发送了提醒；已被其他执行者提醒过时返回 false
     */
    @Transactional
    public boolean notifyOne(ExpiringCouponDTO dto) {
        // 条件更新：多实例/重复执行时只有一次能成功
        if (couponMapper.markExpireNotified(dto.getUserCouponId()) != 1) {
            return false;
        }

        String content = String.format(
                "您有一张「%s」优惠券将于 %s 到期，请尽快使用",
                dto.getTitle(),
                dto.getValidTo().format(FORMATTER));

        pushNotificationService.send(
                dto.getUserId(),
                NotificationType.COUPON.getType(),
                "优惠券即将过期",
                content,
                NotificationType.COUPON.getBizType(),
                dto.getUserCouponId());

        return true;
    }
}