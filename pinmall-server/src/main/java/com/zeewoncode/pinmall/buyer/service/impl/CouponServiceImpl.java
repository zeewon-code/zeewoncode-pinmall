package com.zeewoncode.pinmall.buyer.service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.entity.Coupon;
import com.zeewoncode.pinmall.entity.UserCoupon;
import com.zeewoncode.pinmall.buyer.service.CouponService;
import com.zeewoncode.pinmall.mapper.CouponMapper;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.CouponClaimVO;
import com.zeewoncode.pinmall.vo.CouponOptionVO;
import com.zeewoncode.pinmall.vo.CouponVO;
import com.zeewoncode.pinmall.vo.UserCouponVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 买家优惠券业务实现
 */
@Service
public class CouponServiceImpl implements CouponService {

    /** 优惠券数据访问 */
    @Autowired
    private CouponMapper couponMapper;

    /**
     * 获取优惠券列表
     * @param page
     * @param size
     * @param userId
     * @return
     */
    @Override
    public PageResult<CouponVO> getCoupons(Integer page, Integer size, Long userId) {
        // id,title,type,conditionAmount, discountAmount, discountRate, validTo, remain
        PageHelper.startPage(page, size);
        // 查出有效期内未发完的券
        List<CouponVO> voList =  couponMapper.selectCouponsByValidTime(LocalDateTime.now(), userId);
        PageInfo<CouponVO> couponVOPageInfo = new PageInfo<>(voList);
        if (voList.isEmpty()) {
            return PageResult.empty(couponVOPageInfo);
        }
        PageResult<CouponVO> couponVOPageResult = PageResult.of(couponVOPageInfo, voList);
        return couponVOPageResult;
    }

    /**
     * 领取优惠券
     * @param id
     * @return
     */
    @Override
    @Transactional
    public CouponClaimVO claimCoupon(Long id, Long userId) {
        // 1. 校验券存在且在有效期内
        Coupon coupon = couponMapper.selectById(id, LocalDateTime.now());
        if (coupon == null) {
            throw new BaseException(ErrorCode.COUPON_NOT_EXIST);
        }
        // 判断用户是否已经领取过该优惠券
        if (couponMapper.selectUserCouponByCouponId(id, userId) != null)
            throw new BaseException(ErrorCode.COUPON_CLAIMED);
        // 根据优惠券id对优惠券已领数量+1，每人限领一张
        if (couponMapper.updateCouponCountById(id) != 1)
            throw new BaseException(ErrorCode.COUPON_STOCK_UPDATE_FAILED);
        // 插入用户优惠券记录
        UserCoupon userCoupon = UserCoupon.builder()
                .userId(userId)
                .couponId(id)
                .status(0)
                .build();
        try {
            if (couponMapper.insertUserCoupon(userCoupon) != 1) {
                throw new BaseException(ErrorCode.USER_COUPON_CREATE_FAILED);
            }
        } catch (DuplicateKeyException e) {
            // 并发下同一用户重复领取：抛异常触发事务回滚，issued+1 自动回滚
            throw new BaseException(ErrorCode.COUPON_CLAIMED);
        }

        return CouponClaimVO.builder()
                .userCouponId(userCoupon.getId())
                .build();
    }

    /**
     * 获取我的优惠券列表
     * @param status
     * @param page
     * @param size
     * @return
     */
    @Override
    public PageResult<UserCouponVO> getMyUserCoupons(Integer status, Integer page,
                                                     Integer size, Long userId) {
        PageHelper.startPage(page, size);
        List<UserCouponVO> voList = couponMapper.selectMyUserCoupons(userId, status);
        PageInfo<UserCouponVO> userCouponVOPageInfo = new PageInfo<>(voList);
        if (voList.isEmpty()) {
            return PageResult.empty(userCouponVOPageInfo);
        }
        for (UserCouponVO vo : voList) {
            if (vo.getStatus() == 0) {
                vo.setUsable(1);
            } else vo.setUsable(0);
        }
        return PageResult.of(userCouponVOPageInfo, voList);
    }

    /**
     * 结算页可选券
     * @param totalAmount
     * @return
     */
    @Override
    public List<CouponOptionVO> getCouponOptions(BigDecimal totalAmount, Long userId) {
        // 过滤满减门槛不满足、已过期或已使用的券。
        BigDecimal amount = totalAmount.setScale(2, RoundingMode.HALF_UP);
        // 满减优惠券
        List<CouponOptionVO> couponOptionVOByCondition = couponMapper.selectCouponOptions(amount,
                LocalDateTime.now(), userId, 1);
        // 折扣优惠券（同样需要满足使用门槛）
        List<CouponOptionVO> couponOptionVOByRate = couponMapper.selectCouponOptions(amount,
                LocalDateTime.now(), userId, 2);
        couponOptionVOByCondition.addAll(couponOptionVOByRate);
        return couponOptionVOByCondition;
    }
}
