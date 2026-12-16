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
import com.zeewoncode.pinmall.mapper.RefundMapper;
import com.zeewoncode.pinmall.mapper.CouponMapper;
import com.zeewoncode.pinmall.mapper.PaymentMapper;
import com.zeewoncode.pinmall.mapper.SkuMapper;
import com.zeewoncode.pinmall.support.BalanceService;
import com.zeewoncode.pinmall.support.SeckillOrderHook;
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

import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 商家端订单服务实现：负责订单查询、发货（单个/批量）、修改地址等商家侧操作，
 * 并在关键节点写入物流信息与通知买家。
 */
@Service
@Slf4j
public class OrderServiceImpl implements OrderService {

    /** 物流单号校验正则 */
    private static final Pattern TRACKING_NO_PATTERN = Pattern.compile("^[A-Za-z0-9-]{6,40}$");

    /** 订单数据访问 */
    @Autowired
    private OrderMapper orderMapper;
    /** 店铺数据访问 */
    @Autowired
    private MerchantMapper merchantMapper;
    /** 物流数据访问 */
    @Autowired
    private ShipmentMapper shipmentMapper;
    /** 站内消息推送服务 */
    @Autowired
    private PushNotificationService pushNotificationService;
    /** 快递公司字典 */
    @Autowired
    private LogisticsCompanyCatalog catalog;
    /** 物流信息视图组装器 */
    @Autowired
    private ShipmentAssembler shipmentAssembler;
    /** 退款数据访问 */
    @Autowired
    private RefundMapper refundMapper;
    /** 优惠券数据访问 */
    @Autowired
    private CouponMapper couponMapper;
    /** 支付单数据访问 */
    @Autowired
    private PaymentMapper paymentMapper;
    /** 商品规格数据访问 */
    @Autowired
    private SkuMapper skuMapper;
    /** 账户余额服务 */
    @Autowired
    private BalanceService balanceService;
    /** 秒杀订单钩子 */
    @Autowired
    private SeckillOrderHook seckillOrderHook;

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
     * 商家取消待发货订单：全额退款到买家余额，恢复库存并回退优惠券
     */
    @Override
    @Transactional
    public void cancelOrder(Long orderId, Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) {
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST);
        }
        Order order = orderMapper.selectOrderByIdForUpdate(orderId);
        if (order == null || !merchant.getId().equals(order.getMerchantId())) {
            throw new BaseException(ErrorCode.ORDER_NOT_EXIST, "订单不存在或无权操作");
        }
        if (!Integer.valueOf(1).equals(order.getStatus())) {
            throw new BaseException(ErrorCode.ORDER_STATUS_NOT_ALLOW_OPERATE, "仅待发货订单可以取消");
        }
        // 买家已发起退款时交给售后流程处理，避免重复退款
        if (refundMapper.selectRefundIngByOrderId(orderId) != null) {
            throw new BaseException(ErrorCode.REFUND_ALREADY_EXIST, "该订单有处理中的退款申请");
        }
        if (orderMapper.markMerchantCanceled(orderId, merchant.getId()) != 1) {
            throw new BaseException(ErrorCode.ORDER_STATUS_NOT_ALLOW_OPERATE, "当前订单状态不允许取消");
        }
        // 1.全额退款原路返回买家账户余额
        balanceService.add(order.getUserId(), order.getPayableAmount(),
                BalanceService.TYPE_REFUND, BalanceService.BIZ_ORDER,
                orderId, "商家取消订单退款");
        // 2.恢复商品库存（秒杀库存在活动创建时已预留，不在此处回补）
        if (!seckillOrderHook.isSeckillOrder(orderId)) {
            List<OrderItem> orderItems = orderMapper.selectItemsByOrderId(orderId);
            for (OrderItem orderItem : orderItems) {
                if (skuMapper.restoreStock(orderItem.getSkuId(), orderItem.getQuantity()) != 1) {
                    throw new BaseException(ErrorCode.SKU_STOCK_RESTORE_FAILED);
                }
            }
        }
        // 3.支付单标记为已退款
        if (paymentMapper.updateAlreadyRefundStatusByOrderId(orderId, 3) != 1) {
            throw new BaseException(ErrorCode.PAYMENT_STATUS_UPDATE_FAILED);
        }
        // 4.秒杀订单回补秒杀库存并释放购买资格
        seckillOrderHook.restoreIfSeckill(orderId);
        // 5.回退优惠券（按订单查券，避免把拼团/秒杀差价误判为优惠券）
        UserCoupon usedCoupon = couponMapper.selectUserCouponByUserIdAndOrderId(
                order.getUserId(), orderId);
        if (usedCoupon != null) {
            UserCoupon userCoupon = UserCoupon.builder()
                    .userId(order.getUserId())
                    .orderId(orderId)
                    .status(0)
                    .usedAt(null)
                    .build();
            if (couponMapper.updateUserCouponStatusAndUsedAt(userCoupon) != 1) {
                throw new BaseException(ErrorCode.COUPON_RETURN_FAILED);
            }
        }
        // 6.通知买家
        try {
            pushNotificationService.send(
                    order.getUserId(),
                    NotificationType.ORDER.getType(),
                    "订单已取消",
                    "商家已取消订单「" + order.getOrderNo() + "」，退款 ¥"
                            + order.getPayableAmount().setScale(2, RoundingMode.HALF_UP)
                            + " 已原路返回账户余额",
                    NotificationType.ORDER.getBizType(),
                    orderId);
        } catch (Exception e) {
            log.warn("发送商家取消订单消息失败: orderId={}", orderId, e);
        }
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
                    orderDb.getId());
        } catch (Exception e) {
            log.warn("发送站内订单消息失败: userId={}", orderDb.getUserId(), e);
        }

        return ShipVO.builder()
                .shipmentId(shipment.getId())
                .trackingNo(shipment.getTrackingNo())
                .build();
    }

    /**
     * 校验快递公司是否在支持列表中（兼容传编码或名称），不合法时抛出参数异常。
     *
     * @param carrier 快递公司编码或名称
     */
    private void validateCarrier(String carrier) {
        if (!catalog.contains(carrier)) {
            throw new BaseException(ErrorCode.PARAM_ERROR, "请选择正确的快递公司");
        }
    }

    /**
     * 校验运单号格式：仅允许字母、数字与短横线，长度为 6~40 位，不符合时抛出参数异常。
     *
     * @param trackingNo 运单号
     */
    private void validateTrackingNo(String trackingNo) {
        if (trackingNo == null || !TRACKING_NO_PATTERN.matcher(trackingNo).matches()) {
            throw new BaseException(ErrorCode.PARAM_ERROR, "运单号格式不正确");
        }
    }
}
