package com.zeewoncode.pinmall.mapper;

import com.zeewoncode.pinmall.entity.SeckillActivity;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 秒杀活动数据访问接口
 */
@Mapper
public interface SeckillActivityMapper {

    @Select("SELECT * FROM seckill_activity WHERE deleted_flag = 0 ORDER BY id DESC")
    List<SeckillActivity> selectAll();

    @Select("SELECT * FROM seckill_activity WHERE id = #{id} AND deleted_flag = 0")
    SeckillActivity selectById(Long id);

    @Select("SELECT * FROM seckill_activity " +
            "WHERE merchant_id = #{merchantId} AND deleted_flag = 0 ORDER BY id DESC")
    List<SeckillActivity> selectByMerchantId(Long merchantId);

    /**
     * 逻辑删除：保留活动与秒杀商品记录，供历史订单退款时回补库存
     */
    @Update("UPDATE seckill_activity SET deleted_flag = 1, status = 0 " +
            "WHERE id = #{id} AND deleted_flag = 0")
    int markDeleted(Long id);

    /**
     * 物理删除，仅由清理任务在活动已删除且关联订单全部结清后调用
     */
    @Delete("DELETE FROM seckill_activity WHERE id = #{id}")
    int deleteById(Long id);

    /**
     * 可物理清理的已删除活动：结束时间早于保留期，且不存在仍可能发起售后的成功订单。
     * 成功订单仅在已取消 / 已关闭，或已完成且超过售后期限时，才不再阻止清理
     */
    @Select("SELECT * FROM seckill_activity sa " +
            "WHERE sa.deleted_flag = 1 " +
            "  AND sa.end_time < DATE_SUB(NOW(), INTERVAL #{retentionDays} DAY) " +
            "  AND NOT EXISTS (SELECT 1 FROM seckill_order so " +
            "                  LEFT JOIN orders o ON o.id = so.order_id " +
            "                  WHERE so.activity_id = sa.id AND so.status = 1 " +
            "                    AND (o.id IS NULL " +
            "                         OR o.status IN (0, 1, 2, 6) " +
            "                         OR (o.status = 3 AND COALESCE(o.completed_at, o.created_at) " +
            "                             >= DATE_SUB(NOW(), INTERVAL #{afterSaleDays} DAY)))) " +
            "ORDER BY sa.id LIMIT #{limit}")
    List<SeckillActivity> selectPurgeable(@Param("retentionDays") int retentionDays,
                                          @Param("afterSaleDays") int afterSaleDays,
                                          @Param("limit") int limit);

    /**
     * 买家可见：启用且未结束太久的活动，且所属商家未被冻结/关闭
     */
    @Select("SELECT sa.* FROM seckill_activity sa " +
            "JOIN merchant m ON m.id = sa.merchant_id " +
            "JOIN user u ON u.id = m.user_id " +
            "WHERE sa.status = 1 AND sa.deleted_flag = 0 " +
            "  AND sa.end_time >= NOW() - INTERVAL 1 DAY " +
            "  AND m.deleted_flag = 0 AND m.audit_status = 1 " +
            "  AND u.deleted_flag = 0 AND u.status = 1 AND u.user_type = 2 " +
            "ORDER BY sa.start_time ASC")
    List<SeckillActivity> selectVisible();

    /**
     * 买家可见的单场活动：所属商家被冻结或关闭时返回 null
     */
    @Select("SELECT sa.* FROM seckill_activity sa " +
            "JOIN merchant m ON m.id = sa.merchant_id " +
            "JOIN user u ON u.id = m.user_id " +
            "WHERE sa.id = #{id} AND sa.deleted_flag = 0 " +
            "  AND m.deleted_flag = 0 AND m.audit_status = 1 " +
            "  AND u.deleted_flag = 0 AND u.status = 1 AND u.user_type = 2")
    SeckillActivity selectVisibleById(Long id);

    @Select("SELECT * FROM seckill_activity " +
            "WHERE status = 1 AND deleted_flag = 0 " +
            "  AND start_time <= NOW() AND end_time >= NOW() " +
            "ORDER BY id ASC")
    List<SeckillActivity> selectOngoing();

    @Insert("INSERT INTO seckill_activity (merchant_id, title, start_time, end_time, status) " +
            "VALUES (#{merchantId}, #{title}, #{startTime}, #{endTime}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(SeckillActivity activity);

    @Update("UPDATE seckill_activity SET status = #{status} WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") Integer status);

    /**
     * 编辑活动基础信息，只能修改自己店铺的活动
     */
    @Update("UPDATE seckill_activity SET title = #{title}, start_time = #{startTime}, " +
            "end_time = #{endTime} WHERE id = #{id} AND merchant_id = #{merchantId}")
    int update(SeckillActivity activity);
}
