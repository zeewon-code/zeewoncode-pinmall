package com.zeewoncode.pinmall.task;

import com.zeewoncode.pinmall.entity.Notification;
import com.zeewoncode.pinmall.mapper.NotificationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PushNotificationService {
    private final NotificationMapper notificationMapper;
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
