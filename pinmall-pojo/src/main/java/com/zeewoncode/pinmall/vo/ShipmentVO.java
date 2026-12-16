package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 物流信息展示对象
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShipmentVO implements Serializable {

    /** 物流单 ID */
    private Long shipmentId;
    /** 订单 ID */
    private Long orderId;
    /** 订单编号 */
    private String orderNo;
    private String trackingNo; // 运单号
    private String carrier; // 快递公司
    private Integer status; // 0-待发货 1-已发货 2-配送中 3-已签收
    private String statusText; // 状态文案
    private Boolean canReceive; // 是否可收货
    private LocalDateTime shippedAt; // 发货时间
    private LocalDateTime receivedAt; // 签收时间
    /** 物流单创建时间 */
    private LocalDateTime createdAt;
    private List<ShipmentStep> steps; // 物流运送轨迹
}
