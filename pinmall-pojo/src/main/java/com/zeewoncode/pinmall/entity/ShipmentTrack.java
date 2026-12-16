package com.zeewoncode.pinmall.entity;

import lombok.Builder;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 物流轨迹实体，对应 shipment_track 表
 */
@Data
@Builder
public class ShipmentTrack implements Serializable {

    /** 主键 ID */
    private Long id;
    /** 物流发货 ID */
    private Long shipmentId;
    /** 物流轨迹状态 */
    private Integer status;
    /** 轨迹描述 */
    private String description;
    /** 物流发生时间 */
    private LocalDateTime happenedAt;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
