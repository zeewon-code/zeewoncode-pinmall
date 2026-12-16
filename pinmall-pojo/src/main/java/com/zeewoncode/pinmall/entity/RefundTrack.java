package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 退款退货物流轨迹
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundTrack implements Serializable {

    private Long id; // 主键 ID
    private Long refundId; // 退款单 ID
    private Integer status; // 1已寄出 2运输中 3派送中 4商家已收货
    private String description; // 轨迹描述
    private LocalDateTime happenedAt; // 轨迹发生时间
    private LocalDateTime createdAt; // 创建时间
}
