package com.zeewoncode.pinmall.mapper;

import com.zeewoncode.pinmall.entity.Payment;
import org.apache.ibatis.annotations.*;


/**
 * 支付信息数据访问接口
 */
@Mapper
public interface PaymentMapper {

    /**
     * 插入支付信息
     * @param payment
     */
    @Insert("INSERT INTO payment (payment_no, order_id, user_id, amount, channel, status, paid_at, created_at ) " +
            "VALUES (#{paymentNo}, #{orderId}, #{userId}, #{amount}, #{channel}, #{status}, #{paidAt}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Payment payment);

    @Update("UPDATE payment SET status = 3 WHERE order_id = #{orderId} AND status = 1")
    int refundByOrderId(@Param("orderId") Long orderId);

    @Update("UPDATE payment SET status = #{status} " +
            "WHERE order_id = #{orderId} AND status = 1")
    int updateAlreadyRefundStatusByOrderId(@Param("orderId") Long orderId, @Param("status") Integer status);
}
