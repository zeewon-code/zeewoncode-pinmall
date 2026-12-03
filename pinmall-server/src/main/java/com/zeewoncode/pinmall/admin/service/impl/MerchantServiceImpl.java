package com.zeewoncode.pinmall.admin.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.entity.Merchant;
import com.zeewoncode.pinmall.admin.service.MerchantService;
import com.zeewoncode.pinmall.cache.MerchantCacheEvictor;
import com.zeewoncode.pinmall.mapper.MerchantMapper;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.MerchantVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class MerchantServiceImpl implements MerchantService {

    @Autowired
    private MerchantMapper merchantMapper;
    @Autowired
    private MerchantCacheEvictor merchantCacheEvictor;


    /**
     * 获取店铺列表
     * @param status
     * @param keyword
     * @param page
     * @param size
     * @return
     */
    @Override
    public PageResult<MerchantVO> getMerchantsList(Integer status, String keyword, Integer page, Integer size) {
        PageHelper.startPage(page, size);
        List<MerchantVO> merchantVOList = merchantMapper.selectList(status, keyword);
        PageInfo<MerchantVO> pageInfo = new PageInfo<>(merchantVOList);
        if (merchantVOList == null || merchantVOList.size() == 0) {
            return PageResult.empty(pageInfo);
        }
        return PageResult.of(pageInfo, merchantVOList);
    }

    /**
     * 获取店铺详情
     * @param id
     * @return
     */
    @Override
    public MerchantVO getMerchantDetail(Long id) {
        Merchant merchant = merchantMapper.selectMerchantById(id);
        if (merchant == null || merchant.getDeletedFlag() != 0) {
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST);
        }
        MerchantVO merchantVO = BeanUtil.copyProperties(merchant, MerchantVO.class);
        return merchantVO;
    }

    /**
     * 关店 / 恢复营业
     * @param merchantId
     * @param status
     */
    @Override
    public void updateMerchantStatus(Long merchantId, Integer status) {
        Merchant merchant = merchantMapper.selectMerchantById(merchantId);
        if (merchant == null || merchant.getDeletedFlag() != 0) {
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST);
        }
        if (merchantMapper.updateMerchantStatus(merchantId, status) == 0) {
            throw new BaseException(ErrorCode.MERCHANT_UPDATE_FAILED);
        }
        merchantCacheEvictor.evictStatusChange(merchantId);
    }

}
