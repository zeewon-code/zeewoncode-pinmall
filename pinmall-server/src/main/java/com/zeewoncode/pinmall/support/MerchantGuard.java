package com.zeewoncode.pinmall.support;

import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.entity.Merchant;
import com.zeewoncode.pinmall.entity.User;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.mapper.MerchantMapper;
import com.zeewoncode.pinmall.mapper.UserMapper;
import org.springframework.stereotype.Component;

/**
 * 商家有效性校验：统一拦截不存在、已关闭或被冻结的商家。
 */
@Component
public class MerchantGuard {

    /** 商家数据访问 */
    private final MerchantMapper merchantMapper;
    /** 用户数据访问 */
    private final UserMapper userMapper;

    /**
     * 由 Spring 注入商家与用户数据访问对象。
     *
     * @param merchantMapper 商家数据访问
     * @param userMapper     用户数据访问
     */
    public MerchantGuard(MerchantMapper merchantMapper, UserMapper userMapper) {
        this.merchantMapper = merchantMapper;
        this.userMapper = userMapper;
    }

    /**
     * 商家不存在、已软删或店主账号被冻结时抛出业务异常
     */
    public void ensureActive(Long merchantId) {
        Merchant merchant = merchantMapper.selectMerchantById(merchantId);
        if (merchant == null
                || !Integer.valueOf(0).equals(merchant.getDeletedFlag())) {
            throw new BaseException(ErrorCode.MERCHANT_CLOSED);
        }
        User owner = userMapper.selectById(merchant.getUserId());
        if (owner == null || !Integer.valueOf(1).equals(owner.getStatus())) {
            throw new BaseException(ErrorCode.MERCHANT_CLOSED);
        }
    }
}