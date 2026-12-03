package com.zeewoncode.pinmall.task;

import com.zeewoncode.pinmall.constant.NotificationType;
import com.zeewoncode.pinmall.dto.ExpiringCouponDTO;
import com.zeewoncode.pinmall.mapper.CouponMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;

@Service
@RequiredArgsConstructor
public class CouponExpireNotifier {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final CouponMapper couponMapper;
    private final PushNotificationService pushNotificationService;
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