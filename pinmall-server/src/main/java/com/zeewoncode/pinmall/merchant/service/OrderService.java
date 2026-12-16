package com.zeewoncode.pinmall.merchant.service;

import com.zeewoncode.pinmall.dto.BatchShipDTO;
import com.zeewoncode.pinmall.dto.ShipDTO;
import com.zeewoncode.pinmall.entity.OrderCard;
import com.zeewoncode.pinmall.entity.OrderDetail;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.BatchShipVO;
import com.zeewoncode.pinmall.vo.ShipVO;
import com.zeewoncode.pinmall.vo.ShipmentVO;

/**
 * 商家订单管理业务接口
 */
public interface OrderService {
    /**
     * 获取本店订单列表
     * @param status
     * @param page
     * @param size
     * @param userId
     * @return
     */
    PageResult<OrderCard> getOrderList(Integer status, Integer page, Integer size, Long userId);

    /**
     * 获取本店订单详情
     * @param orderId
     * @param userId
     * @return
     */
    OrderDetail getOrderDetail(Long orderId, Long userId);

    /**
     * 订单发货
     * @param orderId
     * @param dto
     * @param userId
     * @return
     */
    ShipVO ship(Long orderId, ShipDTO dto, Long userId);

    /**
     * 商家取消待发货订单，钱款全额退回买家余额
     * @param orderId 订单id
     * @param userId 当前商家用户id
     */
    void cancelOrder(Long orderId, Long userId);

    /**
     * 批量发货
     * @param dto 批量发货明细
     * @param userId 当前商家用户id
     * @return 成功数量与订单id
     */
    BatchShipVO batchShip(BatchShipDTO dto, Long userId);

    /**
     * 商家查询本店订单物流
     * @param orderId 订单id
     * @param userId 当前商家用户id
     * @return 物流状态与轨迹
     */
    ShipmentVO getShipment(Long orderId, Long userId);
}
