package com.zeewoncode.pinmall.support;

import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.entity.BalanceLog;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.mapper.BalanceLogMapper;
import com.zeewoncode.pinmall.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * 余额变动与流水记录
 */
@Service
@RequiredArgsConstructor
public class BalanceService {

    public static final int TYPE_RECHARGE = 1;
    public static final int TYPE_PAY = 2;
    public static final int TYPE_REFUND = 3;
    public static final int TYPE_GROUPON_REFUND = 4;

    public static final int BIZ_ORDER = 1;
    public static final int BIZ_REFUND = 2;
    public static final int BIZ_GROUPON = 3;

    private final UserMapper userMapper;
    private final BalanceLogMapper balanceLogMapper;

    /**
     * 扣减余额并记录流水
     */
    @Transactional
    public void deduct(Long userId, BigDecimal amount, int type, Integer bizType, Long bizId, String remark) {
        BigDecimal money = amount.setScale(2, RoundingMode.HALF_UP);
        if (userMapper.deductBalance(userId, money) != 1) {
            throw new BaseException(ErrorCode.BALANCE_NOT_ENOUGH,
                    "账户余额不足，本次需支付 ¥" + money);
        }
        BigDecimal balanceAfter = userMapper.selectBalanceById(userId);
        insertLog(userId, type, money.negate(), balanceAfter, bizType, bizId, remark);
    }

    /**
     * 增加余额并记录流水
     */
    @Transactional
    public void add(Long userId, BigDecimal amount, int type, Integer bizType, Long bizId, String remark) {
        BigDecimal money = amount.setScale(2, RoundingMode.HALF_UP);
        if (userMapper.addBalance(userId, money) != 1) {
            throw new BaseException(ErrorCode.USER_UPDATE_FAILED);
        }
        BigDecimal balanceAfter = userMapper.selectBalanceById(userId);
        insertLog(userId, type, money, balanceAfter, bizType, bizId, remark);
    }

    private void insertLog(Long userId, int type, BigDecimal amount, BigDecimal balanceAfter,
                           Integer bizType, Long bizId, String remark) {
        BalanceLog log = BalanceLog.builder()
                .userId(userId)
                .type(type)
                .amount(amount)
                .balanceAfter(balanceAfter)
                .bizType(bizType)
                .bizId(bizId)
                .remark(remark)
                .createdAt(LocalDateTime.now())
                .build();
        if (balanceLogMapper.insert(log) != 1) {
            throw new BaseException(ErrorCode.BALANCE_LOG_FAILED);
        }
    }
}
