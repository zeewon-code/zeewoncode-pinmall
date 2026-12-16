package com.zeewoncode.pinmall.merchant.service;

import com.zeewoncode.pinmall.dto.RefundApproveDTO;
import com.zeewoncode.pinmall.entity.RefundTrack;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.RefundVO;

import java.util.List;

/**
 * 商家退款处理业务接口
 */
public interface RefundService {
    /**
     * 商家退款列表
     * @param page
     * @param size
     * @param status
     * @param userId
     * @return
     */
    PageResult<RefundVO> listRefunds(Integer page, Integer size, Integer status, Long userId);

    /**
     * 商家同意退款
     * @param refundId 退款单id
     * @param dto 退货收货信息（退货退款时必填）
     * @param userId 商家用户id
     */
    void approveRefund(Long refundId, RefundApproveDTO dto, Long userId);

    /**
     * 商家确认收到退货并完成退款
     * @param refundId 退款单id
     * @param userId 商家用户id
     */
    void confirmReturnReceipt(Long refundId, Long userId);

    /**
     * 商家拒绝退款
     * @param refundId
     * @param rejectReason
     * @param userId
     */
    void rejectRefund(Long refundId, String rejectReason, Long userId);

    /**
     * 商家查询退款单的退货物流轨迹
     * @param refundId
     * @param userId
     * @return
     */
    List<RefundTrack> getRefundTracks(Long refundId, Long userId);
}
