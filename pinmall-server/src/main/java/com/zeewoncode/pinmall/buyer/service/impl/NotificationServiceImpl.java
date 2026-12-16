package com.zeewoncode.pinmall.buyer.service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.entity.Notification;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.buyer.service.NotificationService;
import com.zeewoncode.pinmall.mapper.NotificationMapper;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.NotificationVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 买家消息通知业务实现
 */
@Service
public class NotificationServiceImpl implements NotificationService {

    /** 消息通知数据访问 */
    @Autowired
    private NotificationMapper notificationMapper;


    /**
     * 分页查询通知列表
     * @param page
     * @param size
     * @param isRead
     * @param userId
     * @return
     */
    @Override
    public PageResult<NotificationVO> listNotifications(Integer page, Integer size,
                                                        Integer isRead, Long userId) {
        PageHelper.startPage(page, size);
        List<NotificationVO> notificationVOList = notificationMapper.listNotifications(isRead, userId);
        PageInfo<NotificationVO> notificationVOPageInfo = new PageInfo<>(notificationVOList);
        if (notificationVOList.isEmpty()) return PageResult.empty(notificationVOPageInfo);
        for (NotificationVO notificationVO : notificationVOList) {
            notificationVO.setTypeText(notificationTypeText(notificationVO.getType()));
        }
        return PageResult.of(notificationVOPageInfo, notificationVOList);
    }

    /**
     * 查询未读通知数量
     * @param userId
     * @return
     */
    @Override
    public Integer countUnreadNotifications(Long userId) {
        return notificationMapper.countUnreadNotifications(userId);
    }

    /**
     * 标记单条通知为已读
     * @param id
     * @param userId
     */
    @Override
    public void markOneAsRead(Long id, Long userId) {
        // 校验当前通知是否为该用户
        Notification notificationDb = notificationMapper.selectById(id);
        if (notificationDb == null || !notificationDb.getUserId().equals(userId))
            throw new BaseException(ErrorCode.NOTIFICATION_NOT_EXIST);
        if (notificationDb.getIsRead() != 0)
            throw new BaseException(ErrorCode.NOTIFICATION_ALREADY_READ);
        if (notificationMapper.markOneAsReadById(id) != 1)
            throw new BaseException(ErrorCode.NOTIFICATION_READ_FAILED);
    }

    /**
     * 标记所有通知为已读
     * @param userId
     */
    @Override
    public void markAllAsRead(Long userId) {
        List<Long> notificationIds = notificationMapper.selectIdsByUserIdAndIsRead(userId, 0);
        if (notificationIds.isEmpty()) return;
        if (notificationMapper.markAllAsReadByUserId(userId) != notificationIds.size())
            throw new BaseException(ErrorCode.NOTIFICATION_READ_FAILED);
    }

    /**
     * 删除单条通知
     * @param id
     * @param userId
     */
    @Override
    public void deleteOne(Long id, Long userId) {
        Notification notificationDb = notificationMapper.selectById(id);
        if (notificationDb == null || !notificationDb.getUserId().equals(userId))
            throw new BaseException(ErrorCode.NOTIFICATION_NOT_EXIST);
        if (notificationMapper.deleteById(id) != 1)
            throw new BaseException(ErrorCode.NOTIFICATION_DELETE_FAILED);
    }

    // 通知分类文案
    private String notificationTypeText(Integer Type) {
        if (Type == null) {
            return "未知";
        }
        return switch (Type) {
            case 1 -> "订单";
            case 2 -> "物流";
            case 3 -> "拼团";
            case 4 -> "优惠券";
            case 5 -> "系统";
            default -> "未知";
        };
    }
}
