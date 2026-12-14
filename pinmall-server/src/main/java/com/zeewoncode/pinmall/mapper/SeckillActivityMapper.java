package com.zeewoncode.pinmall.mapper;

import com.zeewoncode.pinmall.entity.SeckillActivity;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface SeckillActivityMapper {

    @Select("SELECT * FROM seckill_activity ORDER BY id DESC")
    List<SeckillActivity> selectAll();

    @Select("SELECT * FROM seckill_activity WHERE id = #{id}")
    SeckillActivity selectById(Long id);

    @Select("SELECT * FROM seckill_activity WHERE merchant_id = #{merchantId} ORDER BY id DESC")
    List<SeckillActivity> selectByMerchantId(Long merchantId);

    /**
     * 买家可见：启用且未结束太久的活动
     */
    @Select("SELECT * FROM seckill_activity " +
            "WHERE status = 1 AND end_time >= NOW() - INTERVAL 1 DAY " +
            "ORDER BY start_time ASC")
    List<SeckillActivity> selectVisible();

    @Select("SELECT * FROM seckill_activity " +
            "WHERE status = 1 AND start_time <= NOW() AND end_time >= NOW() " +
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
