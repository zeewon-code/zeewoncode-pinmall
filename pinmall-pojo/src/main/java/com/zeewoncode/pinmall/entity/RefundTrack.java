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

    private Long id;
    private Long refundId;
    private Integer status; // 1已寄出 2运输中 3派送中 4商家已收货
    private String description;
    private LocalDateTime happenedAt;
    private LocalDateTime createdAt;
}
