package com.zeewoncode.pinmall.admin.service;

import com.zeewoncode.pinmall.entity.OrderCard;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.RefundVO;

import java.time.LocalDateTime;

/**
 * 平台订单管理业务接口
 */
public interface OrderService {

    /**
     * 全平台订单查询
     * @param merchantId
     * @param status
     * @param startTime
     * @param endTime
     * @param page
     * @param size
     * @return
     */
    PageResult<OrderCard> selectOrders(Long merchantId, Integer status, LocalDateTime startTime, LocalDateTime endTime, Integer page, Integer size);

    /**
     * 全平台退款查询
     * @param status
     * @param page
     * @param size
     * @return
     */
    PageResult<RefundVO> selectRefunds(Integer status, Integer page, Integer size);
}
