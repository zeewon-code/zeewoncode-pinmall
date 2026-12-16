package com.zeewoncode.pinmall.admin.service;

import com.zeewoncode.pinmall.dto.CouponCreateDTO;
import com.zeewoncode.pinmall.entity.CouponRecord;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.CouponVO;

/**
 * 平台优惠券管理业务接口
 */
public interface CouponService {

    /**
     * 列出优惠券列表（含已领和未领）
     * @param page
     * @param size
     * @return
     */
    PageResult<CouponVO> listCoupons(Integer page, Integer size);

    /**
     * 创建优惠券
     * @param couponCreateDTO
     * @return
     */
    void createCoupon(CouponCreateDTO couponCreateDTO);

    /**
     * 获取优惠券领取/使用记录
      * @param couponId
     * @param page
     * @param size
     * @return
     */
    PageResult<CouponRecord> getCouponRecord(Long couponId, Integer page, Integer size);
}
