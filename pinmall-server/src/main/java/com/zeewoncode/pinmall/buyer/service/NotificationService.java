package com.zeewoncode.pinmall.buyer.service;

import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.NotificationVO;

/**
 * 买家消息通知业务接口
 */
public interface NotificationService {
    /**
     * 分页查询通知列表
     * @param page
     * @param size
     * @param isRead
     * @param userId
     * @return
     */
    PageResult<NotificationVO> listNotifications(Integer page, Integer size, Integer isRead, Long userId);

    /**
     * 查询未读通知数量
     * @param userId
     * @return
     */
    Integer countUnreadNotifications(Long userId);

    /**
     * 标记单条通知为已读
     * @param id
     * @param userId
     */
    void markOneAsRead(Long id, Long userId);

    /**
     * 标记所有通知为已读
     * @param userId
     */
    void markAllAsRead(Long userId);

    /**
     * 删除单条通知
     * @param id
     * @param userId
     */
    void deleteOne(Long id, Long userId);
}
