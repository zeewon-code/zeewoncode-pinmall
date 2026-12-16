package com.zeewoncode.pinmall.task;

import com.zeewoncode.pinmall.dto.ExpiringCouponDTO;
import com.zeewoncode.pinmall.mapper.CouponMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 优惠券过期处理：批量把到期未使用的券置为过期，并给即将到期的券发送提醒。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CouponExpireService {

    /** 提前提醒天数 */
    private static final int REMIND_DAYS = 3;
    /** 日期时间格式 */
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 优惠券数据访问 */
    private final CouponMapper couponMapper;
    /** 优惠券过期提醒发送器 */
    private final CouponExpireNotifier notifier;

    /**
     * 批量把已过有效期且仍为未使用状态的用户优惠券置为过期。
     * 整批在一个事务内完成，返回实际被置为过期的券数量。
     *
     * @return 本次置为过期的优惠券数量
     */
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
