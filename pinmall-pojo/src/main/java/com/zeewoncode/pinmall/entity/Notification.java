package com.zeewoncode.pinmall.entity;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 消息通知实体，对应 notification 表
 */
@Data
@Builder
public class Notification {

    /** 主键 ID */
    private Long id;
    /** 接收用户 ID */
    private Long userId;
    /** 通知类型 */
    private Integer type;
    /** 通知标题 */
    private String title;
    /** 通知内容 */
    private String content;
    /** 关联业务类型 */
    private String bizType;
    /** 关联业务 ID */
    private Long bizId;
    /** 是否已读 */
    private Integer isRead;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 阅读时间 */
    private LocalDateTime readAt;
}
