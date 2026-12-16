package com.zeewoncode.pinmall.task;

import com.zeewoncode.pinmall.entity.Notification;
import com.zeewoncode.pinmall.mapper.NotificationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 站内消息推送：统一写入通知表，供买家/商家消息中心展示。
 */
@Service
@RequiredArgsConstructor
public class PushNotificationService {
    /** 站内通知数据访问 */
    private final NotificationMapper notificationMapper;

    /**
     * 写入一条站内消息，初始为未读状态。
     * 业务侧通过 bizType + bizId 关联具体业务对象（订单、优惠券、拼团等），便于后续跳转。
     *
     * @param userId  接收人用户 ID
     * @param type    消息类型，取自 NotificationType
     * @param title   消息标题
     * @param content 消息正文
     * @param bizType 业务类型标识
     * @param bizId   业务对象 ID
     */
    public void send(Long userId, Integer type,
                     String title, String content,
                     String bizType, Long bizId) {
        Notification n = Notification.builder()
                .userId(userId)
                .type(type)
                .title(title)
                .content(content)
                .bizType(bizType)
                .bizId(bizId)
                .isRead(0)
                .build();
        notificationMapper.insert(n);
    }
}
