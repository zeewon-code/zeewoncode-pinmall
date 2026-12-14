package com.zeewoncode.pinmall.support;

import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.entity.Merchant;
import com.zeewoncode.pinmall.entity.User;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.mapper.MerchantMapper;
import com.zeewoncode.pinmall.mapper.UserMapper;
import org.springframework.stereotype.Component;

@Component
public class MerchantGuard {

    private final MerchantMapper merchantMapper;
    private final UserMapper userMapper;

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