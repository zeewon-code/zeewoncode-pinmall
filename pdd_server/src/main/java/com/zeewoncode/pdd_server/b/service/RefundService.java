package com.zeewoncode.pdd_server.b.service;

import com.zeewoncode.result.PageResult;
import com.zeewoncode.vo.RefundVO;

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
     * @param refundId
     * @param userId
     */
    void approveRefund(Long refundId, Long userId);

    /**
     * 商家拒绝退款
     * @param refundId
     * @param rejectReason
     * @param userId
     */
    void rejectRefund(Long refundId, String rejectReason, Long userId);
}
