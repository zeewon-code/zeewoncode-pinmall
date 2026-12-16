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

    /** 变动类型：充值 */
    public static final int TYPE_RECHARGE = 1;
    /** 变动类型：支付 */
    public static final int TYPE_PAY = 2;
    /** 变动类型：退款 */
    public static final int TYPE_REFUND = 3;
    /** 变动类型：拼团失败退款 */
    public static final int TYPE_GROUPON_REFUND = 4;

    /** 关联业务：订单 */
    public static final int BIZ_ORDER = 1;
    /** 关联业务：退款 */
    public static final int BIZ_REFUND = 2;
    /** 关联业务：拼团 */
    public static final int BIZ_GROUPON = 3;

    /** 用户数据访问 */
    private final UserMapper userMapper;
    /** 余额流水数据访问 */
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

    /**
     * 写入一条余额变动流水，金额带符号（扣减为负数），并记录变动后余额。
     * 流水写入失败会抛业务异常，与余额变更同事务一起回滚。
     *
     * @param userId       用户 ID
     * @param type         变动类型（充值/支付/退款/拼团退款）
     * @param amount       变动金额，扣减传负数
     * @param balanceAfter 变动后的余额快照
     * @param bizType      关联业务类型
     * @param bizId        关联业务 ID
     * @param remark       备注文案
     */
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
