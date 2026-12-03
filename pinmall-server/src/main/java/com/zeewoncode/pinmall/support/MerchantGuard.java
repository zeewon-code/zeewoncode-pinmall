package com.zeewoncode.pinmall.support;

import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.entity.Merchant;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.mapper.MerchantMapper;
import org.springframework.stereotype.Component;

@Component
public class MerchantGuard {

    private final MerchantMapper merchantMapper;

    public MerchantGuard(MerchantMapper merchantMapper) {
        this.merchantMapper = merchantMapper;
    }

    /**
     * 商家不存在、已软删或非营业状态时抛出业务异常
     */
    public void ensureActive(Long merchantId) {
        Merchant merchant = merchantMapper.selectMerchantById(merchantId);
        if (merchant == null
                || !Integer.valueOf(0).equals(merchant.getDeletedFlag())
                || !Integer.valueOf(1).equals(merchant.getStatus())) {
            throw new BaseException(ErrorCode.MERCHANT_CLOSED);
        }
    }
}