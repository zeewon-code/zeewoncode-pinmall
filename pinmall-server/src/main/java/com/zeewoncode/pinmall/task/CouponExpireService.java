package com.zeewoncode.pinmall.task;

import com.zeewoncode.pinmall.dto.ExpiringCouponDTO;
import com.zeewoncode.pinmall.mapper.CouponMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CouponExpireService {

    private static final int REMIND_DAYS = 3;
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final CouponMapper couponMapper;
    private final CouponExpireNotifier notifier;

    @Transactional
    public int markExpired() {
        return couponMapper.markExpiredCoupons();
    }

    /** 不加事务，逐条调用独立的 notifier */
    public int notifyExpiring(int limit) {
        List<ExpiringCouponDTO> list =
                couponMapper.selectExpiringCoupons(REMIND_DAYS, limit);
        int count = 0;
        for (ExpiringCouponDTO dto : list) {
            try {
                if (notifier.notifyOne(dto)) {
                    count++;
                }
            } catch (Exception e) {
                log.error("优惠券过期提醒失败: userCouponId={}", dto.getUserCouponId(), e);
            }
        }
        return count;
    }
}
