package com.zeewoncode.pinmall.mapper;

import com.zeewoncode.pinmall.dto.ExpiringCouponDTO;
import com.zeewoncode.pinmall.entity.Coupon;
import com.zeewoncode.pinmall.entity.CouponRecord;
import com.zeewoncode.pinmall.entity.UserCoupon;
import com.zeewoncode.pinmall.vo.CouponOptionVO;
import com.zeewoncode.pinmall.vo.CouponVO;
import com.zeewoncode.pinmall.vo.UserCouponVO;
import org.apache.ibatis.annotations.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface CouponMapper {
    /**
     * 根据id查询优惠券
     * @param couponId
     * @return
     */
    @Select("SELECT * FROM coupon WHERE id = #{couponId} AND valid_from <= #{now} AND valid_to >= #{now}")
    Coupon selectById(Long couponId, LocalDateTime now);

    /**
     * 根据id查询优惠券并加行锁（用于领券串行化，防止并发重复领取）
     * @param couponId
     * @return
     */
    @Select("SELECT * FROM coupon WHERE id = #{couponId} FOR UPDATE")
    Coupon selectCouponByIdForUpdate(Long couponId);


    /**
     * 根据id查询用户优惠券
     * @param userCouponId
     * @return
     */
    @Select("SELECT * FROM user_coupon WHERE id = #{userCouponId} AND status = 0")
    UserCoupon selectUserCouponById(Long userCouponId);

    /**
     * 更新用户优惠券状态和使用时间
     * @param userCoupon
     */
    @Update("UPDATE user_coupon SET status = #{status}, used_at = #{usedAt}, order_id = null WHERE user_id = #{userId} AND order_id = #{orderId}")
    int updateUserCouponStatusAndUsedAt(UserCoupon userCoupon);

    /**
     * 根据订单id查询用户优惠券
     * @param orderId
     * @return
     */
    @Select("SELECT * FROM user_coupon WHERE order_id = #{orderId} AND user_id = #{userId}")
    UserCoupon selectByOrderId(Long orderId, Long userId);


    /**
     * 更新用户优惠券
     * @param userCoupon
     */
    int updateUserCoupon(UserCoupon userCoupon);


    /**
     * 根据用户id和订单id查询用户优惠券
     * @param userId
     * @param orderId
     * @return
     */
    @Select("SELECT * FROM user_coupon WHERE user_id = #{userId} AND order_id = #{orderId}")
    UserCoupon selectUserCouponByUserIdAndOrderId(Long userId, Long orderId);

    /**
     * 更新用户优惠券订单id为空
     * @param userCoupon
     */
    @Update("UPDATE user_coupon SET order_id = NULL WHERE id = #{id}")
    void updateUserCouponSetOrderIdToNull(UserCoupon userCoupon);

    /**
     * 根据优惠券有效期查询优惠券列表
     * @return
     */
    List<CouponVO> selectCouponsByValidTime(LocalDateTime now, Long userId);

    /**
     * 根据优惠券id对优惠券已领取数量进行加一操作
     * @param couponId
     * @return
     */
    @Update("UPDATE coupon SET issued = issued + 1 WHERE id = #{couponId} AND issued < total")
    int updateCouponCountById(Long couponId);

    /**
     * 插入用户优惠券
     * @param userCoupon
     * @return
     */
    @Options(useGeneratedKeys = true, keyProperty = "id")
    @Insert("INSERT INTO user_coupon (user_id, coupon_id, status) VALUES (#{userId}, #{couponId}, #{status})")
    int insertUserCoupon(UserCoupon userCoupon);

    /**
     * 根据优惠券id和用户id查询用户优惠券
     * @param couponId
     * @param userId
     * @return
     */
    @Select("SELECT * FROM user_coupon WHERE coupon_id = #{couponId} AND user_id = #{userId}")
    UserCoupon selectUserCouponByCouponId(Long couponId, Long userId);

    /**
     * 根据用户id和状态查询用户优惠券列表
     * @param userId
     * @param status
     * @return
     */
    List<UserCouponVO> selectMyUserCoupons(Long userId, Integer status);

    /**
     * 根据总金额、当前时间和用户id查询结算页可选满减优惠券选项列表
     * @param totalAmount
     * @param now
     * @param userId
     * @param couponType
     * @return
     */
    List<CouponOptionVO> selectCouponOptions(BigDecimal totalAmount, LocalDateTime now,
                                             Long userId, Integer couponType);

    /**
     * 列出优惠券列表（含已领和未领）
     * @return
     */
    List<CouponVO> selectCoupons();

    /**
     * 插入优惠券
     * @param coupon
     * @return
     */
    int insert(Coupon coupon);

    /**
     * 根据优惠券id查询优惠券领取记录
     * @param couponId
     * @return
     */
    List<CouponRecord> selectCouponRecord(Long couponId);

    /**
     * 根据状态查询用户优惠券
     * @param status
     * @return
     */
    @Select("SELECT * FROM user_coupon " +
            "WHERE status = #{status} " +
            "ORDER BY id LIMIT #{limit}")
    List<UserCoupon> selectMyUserCouponsByStatus(Integer status, int limit);

    /** 把已过期的未使用券标记为已过期 */
    @Update("UPDATE user_coupon uc " +
            "JOIN coupon c ON c.id = uc.coupon_id " +
            "SET uc.status = 2 " +
            "WHERE uc.status = 0 AND c.valid_to < NOW()")
    int markExpiredCoupons();

    /** 查询 3 天内到期、且还没提醒过的未使用券 */
    @Select("SELECT uc.id AS userCouponId, uc.user_id AS userId, uc.coupon_id AS couponId, " +
            "c.title AS title, c.valid_to AS validTo " +
            "FROM user_coupon uc " +
            "JOIN coupon c ON c.id = uc.coupon_id " +
            "WHERE uc.status = 0 AND uc.expire_notified = 0 " +
            "AND c.valid_to > NOW() " +
            "AND c.valid_to <= DATE_ADD(NOW(), INTERVAL #{days} DAY) " +
            "ORDER BY c.valid_to ASC " +
            "LIMIT #{limit}")
    List<ExpiringCouponDTO> selectExpiringCoupons(@Param("days") int days,
                                                  @Param("limit") int limit);

    /** 条件更新，保证只发一次 */
    @Update("UPDATE user_coupon SET expire_notified = 1 " +
            "WHERE id = #{id} AND expire_notified = 0")
    int markExpireNotified(@Param("id") Long id);
}
