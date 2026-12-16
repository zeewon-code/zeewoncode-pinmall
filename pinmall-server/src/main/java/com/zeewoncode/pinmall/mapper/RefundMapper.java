package com.zeewoncode.pinmall.mapper;

import com.zeewoncode.pinmall.entity.Refund;
import com.zeewoncode.pinmall.entity.RefundItem;
import com.zeewoncode.pinmall.vo.MerchantRefundRank;
import com.zeewoncode.pinmall.vo.RefundStatusDist;
import com.zeewoncode.pinmall.vo.RefundSummaryVO;
import com.zeewoncode.pinmall.vo.RefundTrendItem;
import com.zeewoncode.pinmall.vo.RefundVO;
import org.apache.ibatis.annotations.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 退款单数据访问接口
 */
@Mapper
public interface RefundMapper {

    @Select("SELECT * FROM refund WHERE order_id = #{orderId} AND status IN (0, 1)")
    Refund selectRefundIngByOrderId(Long orderId);

    /**
     * 统计用户处理中的退款单数量（待商家处理 / 退款中）
     */
    @Select("SELECT COUNT(*) FROM refund WHERE user_id = #{userId} AND status IN (0, 1)")
    int countProcessingRefundByUserId(Long userId);

    /**
     * 查询买家已寄回、等待商家收货的退货退款单，用于生成退货物流轨迹
     */
    @Select("SELECT * FROM refund WHERE status = 1 AND refund_type = 2 " +
            "AND return_status = 2 AND return_shipped_at IS NOT NULL")
    List<Refund> selectReturnTracking();

    @Options(useGeneratedKeys = true, keyProperty = "id")
    @Insert("INSERT INTO refund (refund_no, order_id, order_no, user_id, merchant_id, " +
            "payment_id, amount, reason_type, reason_desc, status, reject_reason, " +
            "refund_type, return_status, return_carrier, return_tracking_no, return_shipped_at, " +
            "return_receiver, return_phone, return_address, received_at, " +
            "applied_at, audited_at, refunded_at) " +
            "VALUES (#{refundNo}, #{orderId}, #{orderNo}, #{userId}, #{merchantId}, " +
            "#{paymentId}, #{amount}, #{reasonType}, #{reasonDesc}, #{status}, #{rejectReason}, " +
            "#{refundType}, #{returnStatus}, #{returnCarrier}, #{returnTrackingNo}, #{returnShippedAt}, " +
            "#{returnReceiver}, #{returnPhone}, #{returnAddress}, #{receivedAt}, " +
            "#{appliedAt}, #{auditedAt}, #{refundedAt})")
    int insert(Refund refund);

    @Insert("INSERT INTO refund_item (refund_id, order_item_id, spu_id, sku_id, title, specs, " +
            "image, price, quantity, amount) VALUES (#{refundId}, #{orderItemId}, #{spuId}, #{skuId}, " +
            "#{title}, #{specs}, #{image}, #{price}, #{quantity}, #{amount})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertRefundItem(RefundItem item);

    @Select("SELECT * FROM refund_item WHERE refund_id = #{refundId} ORDER BY id")
    List<RefundItem> selectRefundItemsByRefundId(Long refundId);

    /**
     * 某订单明细已经退款成功的数量
     */
    @Select("SELECT IFNULL(SUM(ri.quantity), 0) FROM refund_item ri " +
            "JOIN refund r ON r.id = ri.refund_id " +
            "WHERE ri.order_item_id = #{orderItemId} AND r.status = 2")
    Integer selectRefundedQuantityByOrderItem(Long orderItemId);

    /**
     * 某订单已经退款成功的总金额
     */
    @Select("SELECT IFNULL(SUM(amount), 0) FROM refund WHERE order_id = #{orderId} AND status = 2")
    BigDecimal selectRefundedAmountByOrderId(Long orderId);

    /**
     * 某订单已经退款成功的商品总数量
     */
    @Select("SELECT IFNULL(SUM(ri.quantity), 0) FROM refund_item ri " +
            "JOIN refund r ON r.id = ri.refund_id " +
            "WHERE r.order_id = #{orderId} AND r.status = 2")
    Integer selectRefundedQuantityByOrderId(Long orderId);

    @Update("UPDATE refund SET status = 1, return_status = 1, " +
            "return_receiver = #{receiver}, return_phone = #{phone}, return_address = #{address}, " +
            "audited_at = #{now} WHERE id = #{refundId} AND status = 0 AND refund_type = 2")
    int updateReturnApprove(@Param("refundId") Long refundId,
                            @Param("receiver") String receiver,
                            @Param("phone") String phone,
                            @Param("address") String address,
                            @Param("now") LocalDateTime now);

    @Update("UPDATE refund SET return_status = 2, return_carrier = #{carrier}, " +
            "return_tracking_no = #{trackingNo}, return_shipped_at = #{now} " +
            "WHERE id = #{refundId} AND status = 1 AND return_status = 1 AND refund_type = 2")
    int updateReturnShipment(@Param("refundId") Long refundId,
                             @Param("carrier") String carrier,
                             @Param("trackingNo") String trackingNo,
                             @Param("now") LocalDateTime now);

    @Update("UPDATE refund SET status = 2, return_status = 3, " +
            "received_at = #{now}, refunded_at = #{now} " +
            "WHERE id = #{refundId} AND status = 1 AND return_status = 2 AND refund_type = 2")
    int confirmReturnReceipt(@Param("refundId") Long refundId,
                             @Param("now") LocalDateTime now);

    @Select("SELECT id AS refundId, order_id AS orderId, refund_no, order_no, amount, reason_type, reason_desc, status, " +
            "reject_reason, refund_type, return_status, return_carrier, return_tracking_no, return_shipped_at, " +
            "return_receiver, return_phone, return_address, received_at, applied_at, audited_at, refunded_at " +
            "FROM refund WHERE order_id = #{orderId} ORDER BY applied_at DESC")
    List<RefundVO> selectRefundVOsByOrderId(Long orderId);

    List<RefundVO> selectRefundVOsByStatusAndUserId(Integer status, Long userId);

    @Select("SELECT * FROM refund WHERE id = #{refundId}")
    Refund selectRefundById(Long refundId);

    @Update("UPDATE refund SET status = #{status}, audited_at = #{now}, refunded_at = #{now} " +
            "WHERE id = #{refundId} AND status = 0")
    int updateRefundStatusById(@Param("refundId") Long refundId,
                               @Param("status") Integer status,
                               @Param("now") LocalDateTime now);

    /**
     * 商家已同意退货、买家尚未寄回时，允许买家取消退货
     */
    @Update("UPDATE refund SET status = 4 WHERE id = #{refundId} " +
            "AND status = 1 AND refund_type = 2 AND return_status = 1")
    int cancelApprovedReturn(Long refundId);

    List<RefundVO> selectRefundVOsByStatusAndMerchantId(Integer status, Long merchantId);

    @Update("UPDATE refund SET status = 3, reject_reason = #{rejectReason}, audited_at = NOW() " +
            "WHERE id = #{refundId} AND status = 0")
    int updateRejectReasonById(Long refundId, String rejectReason);

    List<RefundVO> selectRefundVOsByStatus(Integer status);

    @Select("SELECT COUNT(*) AS totalCount, " +
            "IFNULL(SUM(CASE WHEN status = 2 THEN amount ELSE 0 END), 0) AS totalAmount, " +
            "IFNULL(SUM(CASE WHEN status IN (0,1) THEN 1 ELSE 0 END), 0) AS pendingCount, " +
            "IFNULL(SUM(CASE WHEN refund_type = 2 THEN 1 ELSE 0 END), 0) AS returnCount, " +
            "IFNULL(SUM(CASE WHEN refund_type = 2 AND status = 1 AND return_status IN (1,2) THEN 1 ELSE 0 END), 0) AS returnInProgressCount, " +
            "IFNULL(SUM(CASE WHEN refund_type = 2 AND status = 2 THEN 1 ELSE 0 END), 0) AS returnCompletedCount " +
            "FROM refund")
    RefundSummaryVO selectRefundSummary();

    @Select("SELECT DATE_FORMAT(applied_at, '%m-%d') AS date, COUNT(*) AS count, " +
            "IFNULL(SUM(amount), 0) AS amount FROM refund " +
            "WHERE applied_at >= #{start} " +
            "GROUP BY DATE_FORMAT(applied_at, '%m-%d') ORDER BY MIN(applied_at)")
    List<RefundTrendItem> selectRefundTrend(@Param("start") LocalDateTime start);

    @Select("SELECT status, COUNT(*) AS count, IFNULL(SUM(amount), 0) AS amount " +
            "FROM refund GROUP BY status ORDER BY status")
    List<RefundStatusDist> selectRefundStatusDist();

    @Select("SELECT r.merchant_id AS merchantId, m.shop_name AS shopName, " +
            "COUNT(*) AS refundCount, IFNULL(SUM(r.amount), 0) AS refundAmount " +
            "FROM refund r LEFT JOIN merchant m ON m.id = r.merchant_id " +
            "WHERE r.status = 2 GROUP BY r.merchant_id, m.shop_name " +
            "ORDER BY refundAmount DESC LIMIT #{limit}")
    List<MerchantRefundRank> selectMerchantRefundRank(@Param("limit") int limit);
}
