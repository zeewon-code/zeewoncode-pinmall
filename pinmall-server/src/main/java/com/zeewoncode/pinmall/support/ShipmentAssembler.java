package com.zeewoncode.pinmall.support;

import com.zeewoncode.pinmall.entity.Order;
import com.zeewoncode.pinmall.entity.Shipment;
import com.zeewoncode.pinmall.entity.ShipmentTrack;
import com.zeewoncode.pinmall.vo.ShipmentStep;
import com.zeewoncode.pinmall.vo.ShipmentVO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 物流 VO 组装器，C 端和 B 端共用，保证状态文案和轨迹逻辑一致。
 */
@Component
public class ShipmentAssembler {

    /**
     * 组装物流详情 VO。
     * 未发货时状态取订单状态并不可确认收货；已发货时按最新轨迹细化「运输中/派送中」，
     * 没有轨迹记录时退回仅含发货、签收节点的兜底时间线。
     *
     * @param order    订单
     * @param shipment 发货单，未发货时为 null
     * @param tracks   物流轨迹列表，可为 null
     * @return 物流详情视图
     */
    public ShipmentVO build(Order order, Shipment shipment, List<ShipmentTrack> tracks) {
        ShipmentVO vo = new ShipmentVO();
        vo.setOrderId(order.getId());
        vo.setOrderNo(order.getOrderNo());

        if (shipment == null) {
            vo.setStatus(0);
            vo.setStatusText(orderStatusText(order.getStatus()));
            vo.setCanReceive(false);
            vo.setSteps(Collections.emptyList());
            return vo;
        }

        vo.setShipmentId(shipment.getId());
        vo.setTrackingNo(shipment.getTrackingNo());
        vo.setCarrier(shipment.getCarrier());
        vo.setStatus(shipment.getStatus());
        vo.setShippedAt(shipment.getShippedAt());
        vo.setReceivedAt(shipment.getReceivedAt());
        vo.setCreatedAt(shipment.getCreatedAt());
        vo.setCanReceive(isReceivable(shipment.getStatus(), order.getStatus()));

        List<ShipmentTrack> safeTracks = tracks == null ? Collections.emptyList() : tracks;
        List<ShipmentStep> steps = safeTracks.stream()
                .map(t -> ShipmentStep.builder()
                        .time(t.getHappenedAt())
                        .desc(t.getDescription())
                        .status(t.getStatus())
                        .build())
                .collect(Collectors.toList());
        if (steps.isEmpty()) {
            steps = buildFallbackSteps(shipment);
        }
        vo.setSteps(steps);
        vo.setStatusText(resolveStatusText(shipment, safeTracks));
        return vo;
    }

    /**
     * 解析物流状态文案。
     * 非配送中状态直接使用发货单状态文案；配送中则看最新轨迹阶段，到达派送阶段显示「派送中」，否则「运输中」。
     *
     * @param shipment 发货单
     * @param tracks   物流轨迹列表
     * @return 状态文案
     */
    private String resolveStatusText(Shipment shipment, List<ShipmentTrack> tracks) {
        if (!Integer.valueOf(2).equals(shipment.getStatus())) {
            return shipmentStatusText(shipment.getStatus());
        }
        Integer maxStage = tracks.stream()
                .map(ShipmentTrack::getStatus)
                .max(Integer::compareTo)
                .orElse(null);
        return maxStage != null && maxStage >= 3 ? "派送中" : "运输中";
    }

    /**
     * 判断当前是否可执行确认收货：订单为待收货，且发货单处于已发货或配送中状态。
     *
     * @param shipmentStatus 发货单状态
     * @param orderStatus    订单状态
     * @return true 表示可确认收货
     */
    private boolean isReceivable(Integer shipmentStatus, Integer orderStatus) {
        return orderStatus != null && orderStatus == 2
                && shipmentStatus != null
                && (shipmentStatus == 1 || shipmentStatus == 2);
    }

    /**
     * 发货单状态转中文文案：1 已发货、2 配送中、3 已签收、4 已取消，未知状态按待发货展示。
     *
     * @param status 发货单状态
     * @return 状态文案
     */
    private String shipmentStatusText(Integer status) {
        if (status == null) {
            return "待发货";
        }
        return switch (status) {
            case 1 -> "已发货";
            case 2 -> "配送中";
            case 3 -> "已签收";
            case 4 -> "已取消";
            default -> "待发货";
        };
    }

    /**
     * 订单状态转中文文案：0 待付款、1 待发货、2 待收货、3 已完成、4 已取消、5 已关闭、6 待成团。
     *
     * @param status 订单状态
     * @return 状态文案
     */
    private String orderStatusText(Integer status) {
        if (status == null) {
            return "待发货";
        }
        return switch (status) {
            case 0 -> "待付款";
            case 1 -> "待发货";
            case 2 -> "待收货";
            case 3 -> "已完成";
            case 4 -> "已取消";
            case 5 -> "已关闭";
            case 6 -> "待成团";
            default -> "未知状态";
        };
    }

    /**
     * 无轨迹记录时构造兜底时间线：按时间倒序仅包含已签收、商家已发货两个节点。
     *
     * @param shipment 发货单
     * @return 兜底物流节点列表，可能为空
     */
    private List<ShipmentStep> buildFallbackSteps(Shipment shipment) {
        List<ShipmentStep> steps = new ArrayList<>();
        if (shipment.getReceivedAt() != null) {
            steps.add(ShipmentStep.builder()
                    .time(shipment.getReceivedAt())
                    .status(3)
                    .desc("快件已签收")
                    .build());
        }
        if (shipment.getShippedAt() != null) {
            steps.add(ShipmentStep.builder()
                    .time(shipment.getShippedAt())
                    .status(1)
                    .desc("商家已发货")
                    .build());
        }
        return steps;
    }
}
