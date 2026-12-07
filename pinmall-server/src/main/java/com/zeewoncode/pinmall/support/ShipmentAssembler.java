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

    private boolean isReceivable(Integer shipmentStatus, Integer orderStatus) {
        return orderStatus != null && orderStatus == 2
                && shipmentStatus != null
                && (shipmentStatus == 1 || shipmentStatus == 2);
    }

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
