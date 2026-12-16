package com.zeewoncode.pinmall.mapper;

import com.zeewoncode.pinmall.entity.SeckillOrder;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 秒杀订单数据访问接口
 */
@Mapper
public interface SeckillOrderMapper {

    @Insert("INSERT INTO seckill_order " +
            "(request_id, user_id, activity_id, seckill_sku_id, status) " +
            "VALUES (#{requestId}, #{userId}, #{activityId}, #{seckillSkuId}, 0)")
    int insertProcessing(SeckillOrder order);

    /**
     * 失败记录：requestId 已存在时更新为失败
     */
    @Insert("INSERT INTO seckill_order " +
            "(request_id, user_id, activity_id, seckill_sku_id, status, fail_reason) " +
            "VALUES (#{requestId}, #{userId}, #{activityId}, #{seckillSkuId}, 2, #{failReason}) " +
            "ON DUPLICATE KEY UPDATE status = 2, fail_reason = #{failReason}")
    int insertFailed(SeckillOrder order);

    @Select("SELECT * FROM seckill_order WHERE request_id = #{requestId}")
    SeckillOrder selectByRequestId(String requestId);

    @Select("SELECT * FROM seckill_order WHERE order_id = #{orderId}")
    SeckillOrder selectByOrderId(Long orderId);

    @Update("UPDATE seckill_order SET status = 1, order_id = #{orderId} " +
            "WHERE request_id = #{requestId} AND status = 0")
    int markSuccess(@Param("requestId") String requestId,
                    @Param("orderId") Long orderId);

    @Update("UPDATE seckill_order SET status = 2, fail_reason = #{reason} " +
            "WHERE request_id = #{requestId} AND status = 0")
    int markFailed(@Param("requestId") String requestId,
                   @Param("reason") String reason);

    @Update("UPDATE seckill_order SET status = 2, fail_reason = #{reason} " +
            "WHERE order_id = #{orderId} AND status = 1")
    int markClosedByOrderId(@Param("orderId") Long orderId,
                            @Param("reason") String reason);

    @Select("SELECT * FROM seckill_order " +
            "WHERE status = 0 AND created_at < #{deadline} LIMIT 200")
    List<SeckillOrder> selectStaleProcessing(LocalDateTime deadline);

    @Select("SELECT COUNT(*) FROM seckill_order " +
            "WHERE seckill_sku_id = #{seckillSkuId} AND status = 1")
    int countSuccess(Long seckillSkuId);

    /**
     * 活动下的成功抢购订单数
     */
    @Select("SELECT COUNT(*) FROM seckill_order " +
            "WHERE activity_id = #{activityId} AND status = 1")
    int countSuccessByActivity(Long activityId);

    /**
     * 活动下已支付金额（待付款不计入，已取消不计入）
     */
    @Select("SELECT COALESCE(SUM(o.payable_amount), 0) " +
            "FROM seckill_order so JOIN orders o ON o.id = so.order_id " +
            "WHERE so.activity_id = #{activityId} AND so.status = 1 " +
            "AND o.status IN (1, 2, 3)")
    BigDecimal sumPaidAmountByActivity(Long activityId);
}
