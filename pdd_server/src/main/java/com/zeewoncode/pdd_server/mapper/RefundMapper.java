package com.zeewoncode.pdd_server.mapper;

import com.zeewoncode.entity.Refund;
import com.zeewoncode.vo.RefundVO;
import org.apache.ibatis.annotations.*;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface RefundMapper {
    /**
     * 根据订单id查询正在进行的退款单
     * @param orderId
     * @return
     */
    @Select("SELECT * FROM refund WHERE order_id = #{orderId} " +
            "AND status in (0, 1)")
    Refund selectRefundIngByOrderId(Long orderId);

    /**
     * 插入退款单
     * @param refund
     * @return
     */
    @Options(useGeneratedKeys = true, keyProperty = "id")
    @Insert("INSERT INTO refund (refund_no, order_id, order_no, user_id, merchant_id, " +
            "payment_id, amount, reason_type, reason_desc, status, reject_reason, " +
            "applied_at, audited_at, refunded_at, update_at) " +
            "VALUES (#{refundNo}, #{orderId}, #{orderNo}, #{userId}, #{merchantId}, " +
            "#{paymentId}, #{amount}, #{reasonType}, #{reasonDesc}, #{status}, #{rejectReason}, " +
            "#{appliedAt}, #{auditedAt}, #{refundedAt}, #{updateAt})")
    int insert(Refund refund);

    /**
     * 根据订单id查询退款单列表(最新的在前面)
     * @param orderId
     * @return
     */
    @Select("SELECT refund_no, order_no, amount, reason_type, reason_desc, status," +
            "reject_reason, applied_at, audited_at, refunded_at" +
            " FROM refund WHERE order_id = #{orderId} ORDER BY applied_at DESC ")
    List<RefundVO> selectRefundVOsByOrderId(Long orderId);

    /**
     * 根据状态查询退款单列表(最新的在前面)
     * @param status
     * @return
     */
    List<RefundVO> selectRefundVOsByStatusAndUserId(Integer status, Long userId);

    /**
     * 根据退款单id查询退款单
     * @param refundId
     * @return
     */
    @Select("SELECT * FROM refund WHERE id = #{refundId}")
    Refund selectRefundById(Long refundId);

    /**
     * 根据退款单id更新退款单状态
     * @param refundId
     * @param status
     * @param now
     * @return
     */
    int updateRefundStatusById(Long refundId, Integer status, LocalDateTime now);

    /**
     * 根据状态和商家id查询退款单列表(最新的在前面)
     * @param status
     * @param merchantId
     * @return
     */
    List<RefundVO> selectRefundVOsByStatusAndMerchantId(Integer status, Long merchantId);

    /**
     * 根据退款单id更新退款单拒绝原因
     * @param refundId
     * @param rejectReason
     * @return
     */
    @Update("UPDATE refund SET status = 3, reject_reason = #{rejectReason}, audited_at = NOW() " +
            "WHERE id = #{refundId} AND status = 0")
    int updateRejectReasonById(Long refundId, String rejectReason);

    /**
     * 根据状态查询退款单列表(最新的在前面)
     * @param status
     * @return
     */
    List<RefundVO> selectRefundVOsByStatus(Integer status);
}
