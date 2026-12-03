package com.zeewoncode.pinmall.buyer.service;

/**
 * 确认收货核心服务，用户手动确认和系统自动确认共用。
 */
public interface OrderReceiveService {

    /**
     * 确认收货
     * @param orderId 订单id
     * @param auto 是否系统自动确认
     */
    void receive(Long orderId, boolean auto);
}
