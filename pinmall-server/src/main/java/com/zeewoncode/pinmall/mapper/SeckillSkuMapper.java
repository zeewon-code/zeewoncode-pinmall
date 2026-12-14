package com.zeewoncode.pinmall.mapper;

import com.zeewoncode.pinmall.entity.SeckillSku;
import com.zeewoncode.pinmall.vo.SeckillSkuVO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface SeckillSkuMapper {

    @Select("SELECT * FROM seckill_sku WHERE id = #{id}")
    SeckillSku selectById(Long id);

    @Select("SELECT * FROM seckill_sku WHERE activity_id = #{activityId} ORDER BY id")
    List<SeckillSku> selectByActivityId(Long activityId);

    @Select("SELECT ss.* FROM seckill_sku ss " +
            "JOIN seckill_activity sa ON sa.id = ss.activity_id " +
            "WHERE sa.status = 1 AND sa.start_time <= NOW() AND sa.end_time >= NOW() " +
            "ORDER BY ss.id")
    List<SeckillSku> selectOngoing();

    @Select("SELECT ss.id AS seckillSkuId, ss.activity_id AS activityId, " +
            "ss.sku_id AS skuId, s.spu_id AS spuId, sp.title AS title, " +
            "s.specs AS specs, COALESCE(s.image, sp.main_image) AS image, " +
            "s.price AS originalPrice, ss.seckill_price AS seckillPrice, " +
            "ss.available_stock AS stock, ss.total_stock AS totalStock, " +
            "(ss.total_stock - ss.available_stock) AS soldCount, " +
            "ss.per_user_limit AS perUserLimit " +
            "FROM seckill_sku ss " +
            "JOIN sku s ON s.id = ss.sku_id " +
            "JOIN spu sp ON sp.id = s.spu_id " +
            "WHERE ss.activity_id = #{activityId} " +
            "ORDER BY ss.id")
    List<SeckillSkuVO> selectDetailByActivityId(Long activityId);

    @Insert("INSERT INTO seckill_sku " +
            "(activity_id, sku_id, seckill_price, total_stock, available_stock, per_user_limit) " +
            "VALUES (#{activityId}, #{skuId}, #{seckillPrice}, #{totalStock}, " +
            "#{availableStock}, #{perUserLimit})")
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(SeckillSku seckillSku);

    /**
     * 活动开始前编辑时重建秒杀商品
     */
    @Delete("DELETE FROM seckill_sku WHERE activity_id = #{activityId}")
    int deleteByActivityId(Long activityId);

    /**
     * 数据库条件扣减，最终防超卖
     */
    @Update("UPDATE seckill_sku SET available_stock = available_stock - 1 " +
            "WHERE id = #{id} AND available_stock >= 1")
    int deductStock(Long id);

    /**
     * 取消/超时回补，不能超过总库存
     */
    @Update("UPDATE seckill_sku SET available_stock = available_stock + 1 " +
            "WHERE id = #{id} AND available_stock < total_stock")
    int restoreStock(Long id);
}
