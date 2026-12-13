package com.zeewoncode.pinmall.mapper;


import com.zeewoncode.pinmall.entity.Merchant;
import com.zeewoncode.pinmall.vo.MerchantVO;
import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface MerchantMapper {
    /**
     * 根据ID查询商户信息
     * @param merchantId
     * @return
     */
    @Select("SELECT * FROM merchant WHERE id = #{merchantId}")
    Merchant selectMerchantById(Long merchantId);

    /**
     * 根据店铺名称查询商户信息
     * @param shopName
     * @return
     */
    @Select("SELECT * FROM merchant WHERE shop_name = #{shopName}")
    Merchant selectMerchantByShopName(String shopName);

    /**
     * 插入商户信息
     * @param merchant
     * @return
     */
    @Options(useGeneratedKeys = true, keyProperty = "id")
    @Insert("INSERT INTO merchant (shop_name, logo, status, audit_status, " +
            "audit_remark, audited_at, user_id, created_at, deleted_flag) " +
            "VALUES (#{shopName}, #{logo}, #{status}, #{auditStatus}, " +
            "#{auditRemark}, #{auditedAt}, #{userId}, #{createdAt}, #{deletedFlag})")
    int insert(Merchant merchant);

    /**
     * 根据用户ID查询商户信息
     * @param userId
     * @return
     */
    @Select("SELECT * FROM merchant WHERE user_id = #{userId}")
    Merchant selectMerchantByUserId(Long userId);

    /**
     * 更新商户信息
     * @param merchant
     * @return
     */
    int update(Merchant merchant);

    /**
     * 根据店铺状态和店铺名关键字查询商户列表
     * @param status
     * @param keyword
     * @return
     */
    List<MerchantVO> selectList(Integer status, Integer auditStatus, String keyword);

    /**
     * 根据商户ID和状态更新商户状态
     * @param merchantId
     * @param status
     * @return
     */
    @Update("UPDATE merchant SET status = #{status} WHERE id = #{merchantId}")
    int updateMerchantStatus(Long merchantId, Integer status);

    /**
     * 管理员审核通过：记录审核结果，店铺仍保持停业，等待买家点击开店
     */
    @Update("UPDATE merchant SET audit_status = 1, status = 0, audit_remark = NULL, " +
            "audited_at = NOW() WHERE id = #{merchantId} AND audit_status = 0 AND deleted_flag = 0")
    int approveApply(Long merchantId);

    /**
     * 管理员审核拒绝
     */
    @Update("UPDATE merchant SET audit_status = 2, audit_remark = #{remark}, " +
            "audited_at = NOW() WHERE id = #{merchantId} AND audit_status = 0 AND deleted_flag = 0")
    int rejectApply(Long merchantId, String remark);

    /**
     * 买家确认开店：审核通过且未营业的店铺才允许激活
     */
    @Update("UPDATE merchant SET status = 1 WHERE id = #{merchantId} AND user_id = #{userId} " +
            "AND audit_status = 1 AND status = 0 AND deleted_flag = 0")
    int activateShop(Long merchantId, Long userId);

    /**
     * 审核被拒绝后重新提交申请
     */
    @Update("UPDATE merchant SET shop_name = #{shopName}, logo = #{logo}, status = 0, " +
            "audit_status = 0, audit_remark = NULL, audited_at = NULL, created_at = NOW() " +
            "WHERE id = #{id} AND user_id = #{userId} AND audit_status = 2")
    int reapply(Merchant merchant);

    /**
     * 查询商户总数
     * @return
     */
    @Select("SELECT COUNT(*) FROM merchant WHERE deleted_flag = 0")
    Long selectCount();
}
