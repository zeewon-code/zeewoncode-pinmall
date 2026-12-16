package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 消息通知展示对象
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationVO implements Serializable {
    /** 消息 ID */
    private Long id;
    /** 消息类型 */
    private Integer type;
    /** 消息类型文案 */
    private String typeText;
    /** 消息标题 */
    private String title;
    /** 消息内容 */
    private String content;
    /** 业务类型 */
    private String bizType;
    /** 关联业务 ID */
    private Long bizId;
    /** 是否已读 */
    private Integer isRead;
    /** 消息创建时间 */
    private LocalDateTime createdAt;
}
