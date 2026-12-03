package com.zeewoncode.pinmall.merchant.service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.constant.NotificationType;
import com.zeewoncode.pinmall.dto.BatchShipDTO;
import com.zeewoncode.pinmall.dto.BatchShipItemDTO;
import com.zeewoncode.pinmall.dto.ShipDTO;
import com.zeewoncode.pinmall.entity.*;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.merchant.service.OrderService;
import com.zeewoncode.pinmall.merchant.service.support.LogisticsCompanyCatalog;
import com.zeewoncode.pinmall.mapper.MerchantMapper;
import com.zeewoncode.pinmall.mapper.OrderMapper;
import com.zeewoncode.pinmall.mapper.ShipmentMapper;
import com.zeewoncode.pinmall.support.ShipmentAssembler;
import com.zeewoncode.pinmall.task.PushNotificationService;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.BatchShipVO;
import com.zeewoncode.pinmall.vo.ShipVO;
import com.zeewoncode.pinmall.vo.ShipmentVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Service
@Slf4j
public class OrderServiceImpl implements OrderService {

    private static final Pattern TRACKING_NO_PATTERN = Pattern.compile("^[A-Za-z0-9-]{6,40}$");

    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private MerchantMapper merchantMapper;
    @Autowired
    private ShipmentMapper shipmentMapper;
    @Autowired
    private PushNotificationService pushNotificationService;
    @Autowired
    private LogisticsCompanyCatalog catalog;
    @Autowired
    private ShipmentAssembler shipmentAssembler;

    /**
     * 获取本店订单列表
     */
    @Override
    public PageResult<OrderCard> getOrderList(Integer status, Integer page, Integer size, Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) {
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST);
        }
        PageHelper.startPage(page, size);
        List<OrderCard> orderList = orderMapper.selectOrderList(null, status, merchant.getId(), null, null);
        PageInfo<OrderCard> pageInfo = new PageInfo<>(orderList);
        if (orderList.isEmpty()) {
            return PageResult.empty(pageInfo);
        }
        return PageResult.of(pageInfo, orderList);
    }

    /**
     * 获取本店订单详情
     */
    @Override
    public OrderDetail getOrderDetail(Long orderId, Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) {
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST);
        }
        OrderDetail orderDetail = orderMapper.selectOrderDetail(null, merchant.getId(), orderId);
        if (orderDetail == null) {
            throw new BaseException(ErrorCode.ORDER_NOT_EXIST);
        }
        Receiver receiver = orderMapper.selectReceiverByOrderId(orderId);
        Shipment shipment = shipmentMapper.selectShipmentByOrderId(orderId);
        ShipVO shipVO = new ShipVO();
        if (shipment != null) {
            shipVO = ShipVO.builder()
                    .shipmentId(shipment.getId())
                    .trackingNo(shipment.getTrackingNo())
                    .build();
        }
        orderDetail.setShipVO(shipVO);
        orderDetail.setReceiver(receiver != null ? receiver : null);
        return orderDetail;
    }

    /**
     * 订单发货
     */
    @Override
    @Transactional
    public ShipVO ship(Long orderId, ShipDTO dto, Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) {
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST);
        }
        Order orderDb = orderMapper.selectOrderById(orderId);
        if (orderDb == null || !merchant.getId().equals(orderDb.getMerchantId())) {
            throw new BaseException(ErrorCode.ORDER_NOT_EXIST, "订单不存在或无权操作");
        }
        if (orderDb.getStatus() != 1) {
            throw new BaseException(ErrorCode.ORDER_STATUS_NOT_ALLOW_OPERATE, "当前订单状态不允许发货");
        }
        validateCarrier(dto.getCarrier());
        validateTrackingNo(dto.getTrackingNo());
        return shipOne(orderDb, merchant.getId(), dto.getCarrier(), dto.getTrackingNo());
    }

    /**
     * 批量发货：全部校验通过后统一写库，任何一单异常都会回滚整批
     */
    @Override
    @Transactional
    public BatchShipVO batchShip(BatchShipDTO dto, Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) {
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST);
        }

        List<BatchShipItemDTO> items = dto.getItems().stream()
                .sorted(Comparator.comparing(BatchShipItemDTO::getOrderId))
                .toList();
        Set<Long> orderIds = new HashSet<>();
        Map<Long, Order> orderMap = new HashMap<>();

        for (BatchShipItemDTO item : items) {
            if (!orderIds.add(item.getOrderId())) {
                throw new BaseException(ErrorCode.PARAM_ERROR, "存在重复订单");
            }
            Order order = orderMapper.selectOrderByIdForUpdate(item.getOrderId());
            if (order == null || !merchant.getId().equals(order.getMerchantId())) {
                throw new BaseException(ErrorCode.ORDER_NOT_EXIST,
                        "订单 " + item.getOrderId() + " 不存在或无权操作");
            }
            if (order.getStatus() != 1) {
                throw new BaseException(ErrorCode.ORDER_STATUS_NOT_ALLOW_OPERATE,
                        "订单 " + order.getOrderNo() + " 当前状态不允许发货");
            }
            validateCarrier(item.getCarrier());
            validateTrackingNo(item.getTrackingNo());
            orderMap.put(order.getId(), order);
        }

        List<Long> shippedIds = new ArrayList<>();
        for (BatchShipItemDTO item : items) {
            shipOne(orderMap.get(item.getOrderId()), merchant.getId(),
                    item.getCarrier(), item.getTrackingNo());
            shippedIds.add(item.getOrderId());
        }

        return BatchShipVO.builder()
                .successCount(shippedIds.size())
                .orderIds(shippedIds)
                .build();
    }

    /**
     * 商家查询本店订单物流
     */
    @Override
    public ShipmentVO getShipment(Long orderId, Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) {
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST);
        }
        Order order = orderMapper.selectOrderById(orderId);
        if (order == null || !merchant.getId().equals(order.getMerchantId())) {
            throw new BaseException(ErrorCode.ORDER_NOT_EXIST);
        }
        Shipment shipment = shipmentMapper.selectShipmentByOrderId(orderId);
        List<ShipmentTrack> tracks = shipment == null
                ? List.of()
                : shipmentMapper.selectTracksByShipmentId(shipment.getId());
        return shipmentAssembler.build(order, shipment, tracks);
    }

    /**
     * 单笔发货核心逻辑，单个发货和批量发货共用
     */
    private ShipVO shipOne(Order orderDb, Long merchantId, String carrier, String trackingNo) {
        if (orderMapper.markShipped(orderDb.getId(), merchantId) != 1) {
            throw new BaseException(ErrorCode.ORDER_STATUS_NOT_ALLOW_OPERATE, "当前订单状态不允许发货");
        }

        LocalDateTime now = LocalDateTime.now();
        Shipment shipment = Shipment.builder()
                .orderId(orderDb.getId())
                .trackingNo(trackingNo)
                .carrier(carrier)
                .status(1)
                .shippedAt(now)
                .build();
        if (shipmentMapper.insert(shipment) == 0) {
            throw new BaseException(ErrorCode.SHIPMENT_ADD_FAILED);
        }

        ShipmentTrack track = ShipmentTrack.builder()
                .shipmentId(shipment.getId())
                .status(1)
                .happenedAt(now)
                .description("商家已发货:" + carrier + " 已揽收")
                .createdAt(now)
                .build();
        if (shipmentMapper.insertTrack(track) == 0) {
            throw new BaseException(ErrorCode.SHIPMENT_ADD_FAILED);
        }

        try {
            String content = String.format("运单号：「%s」，点击查看物流", shipment.getTrackingNo());
            pushNotificationService.send(
                    orderDb.getUserId(),
                    NotificationType.SHIPMENT.getType(),
                    "商家已发货",
                    content,
                    NotificationType.SHIPMENT.getBizType(),
                    shipment.getId());
        } catch (Exception e) {
            log.warn("发送站内订单消息失败: userId={}", orderDb.getUserId(), e);
        }

        return ShipVO.builder()
                .shipmentId(shipment.getId())
                .trackingNo(shipment.getTrackingNo())
                .build();
    }

    private void validateCarrier(String carrier) {
        if (!catalog.contains(carrier)) {
            throw new BaseException(ErrorCode.PARAM_ERROR, "请选择正确的快递公司");
        }
    }

    private void validateTrackingNo(String trackingNo) {
        if (trackingNo == null || !TRACKING_NO_PATTERN.matcher(trackingNo).matches()) {
            throw new BaseException(ErrorCode.PARAM_ERROR, "运单号格式不正确");
        }
    }
}
