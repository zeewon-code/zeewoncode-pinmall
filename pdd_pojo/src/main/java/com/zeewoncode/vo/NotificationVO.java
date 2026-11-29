package com.zeewoncode.vo;

import lombok.Builder;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@Builder
public class NotificationVO implements Serializable {
    private Long id;
    private Integer type;
    private String typeText;
    private String title;
    private String content;
    private String bizType;
    private Long bizId;
    private Integer isRead;
    private LocalDateTime createdAt;
}
