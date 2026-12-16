package com.zeewoncode.pinmall.buyer.service.impl;


import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.pinmall.lock.LockKeys;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.constant.NotificationType;
import com.zeewoncode.pinmall.dto.RefundApplyDTO;
import com.zeewoncode.pinmall.dto.RefundItemDTO;
import com.zeewoncode.pinmall.dto.RefundReturnShipDTO;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.entity.*;
import com.zeewoncode.pinmall.buyer.service.OrderReceiveService;
import com.zeewoncode.pinmall.buyer.service.OrderService;
import com.zeewoncode.pinmall.lock.LockExecutor;
import com.zeewoncode.pinmall.mapper.*;
import com.zeewoncode.pinmall.dto.OrderCreateDTO;
import com.zeewoncode.pinmall.dto.OrderItemDTO;
import com.zeewoncode.pinmall.dto.OrderPreviewDTO;
import com.zeewoncode.pinmall.support.BalanceService;
import com.zeewoncode.pinmall.support.CouponDiscountCalculator;
import com.zeewoncode.pinmall.support.MerchantGuard;
import com.zeewoncode.pinmall.support.RefundAmountCalculator;
import com.zeewoncode.pinmall.support.ShipmentAssembler;
import com.zeewoncode.pinmall.support.ShippingFeeCalculator;
import com.zeewoncode.pinmall.task.OrderTimeoutService;
import com.zeewoncode.pinmall.task.PushNotificationService;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.support.SeckillOrderHook;
import com.zeewoncode.pinmall.utils.SnowflakeIdGenerator;
import com.zeewoncode.pinmall.vo.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * C 端订单服务：负责下单拆单、结算预览、支付、取消、收货、物流查询以及退款申请等全流程
 * <p>下单使用分布式锁保证同一用户串行结算；支付使用行锁串行化同一订单；
 * 拼团订单支付成功后进入待成团，成团后统一转待发货</p>
 */
@Service
@Slf4j
public class OrderServiceImpl implements OrderService {

    /** 订单数据访问 */
    @Autowired
    private OrderMapper orderMapper;
    /** 商品 SKU 数据访问 */
    @Autowired
    private SkuMapper skuMapper;
    /** 雪花算法 ID 生成器 */
    @Autowired
    private SnowflakeIdGenerator snowflakeIdGenerator;
    /** 商品 SPU 数据访问 */
    @Autowired
    private SpuMapper spuMapper;
    /** 收货地址数据访问 */
    @Autowired
    private AddressMapper addressMapper;
    /** 优惠券数据访问 */
    @Autowired
    private CouponMapper couponMapper;
    /** 购物车数据访问 */
    @Autowired
    private CartMapper cartMapper;
    /** 支付单数据访问 */
    @Autowired
    private PaymentMapper paymentMapper;
    /** 物流单数据访问 */
    @Autowired
    private ShipmentMapper shipmentMapper;
    /** 退款单数据访问 */
    @Autowired
    private RefundMapper refundMapper;
    /** 站内消息推送服务 */
    @Autowired
    private PushNotificationService pushNotificationService;
    /** 商家状态校验器 */
    @Autowired
    private MerchantGuard merchantGuard;
    /** 物流信息组装器 */
    @Autowired
    private ShipmentAssembler shipmentAssembler;
    /** 确认收货服务 */
    @Autowired
    private OrderReceiveService orderReceiveService;
    /** 商家数据访问 */
    @Autowired
    private MerchantMapper merchantMapper;
    /** 用户余额服务 */
    @Autowired
    private BalanceService balanceService;
    /** 分布式锁执行器 */
    @Autowired
    private LockExecutor lockExecutor;
    /** 秒杀订单回调钩子 */
    @Autowired
    private SeckillOrderHook seckillOrderHook;
    /** 拼团数据访问 */
    @Autowired
    private GrouponMapper grouponMapper;
    /** 退款物流轨迹数据访问 */
    @Autowired
    private RefundTrackMapper refundTrackMapper;
    /** 订单超时处理服务 */
    @Autowired
    private OrderTimeoutService orderTimeoutService;


    //定义超时时长为 15 分钟
    /** 待付款超时时间（分钟） */
    private static final long PAY_TIMEOUT_MINUTES = 15;

    /** 售后期限（天），从订单确认收货时间起算 */
    @Value("${app.order.after-sale-days:7}")
    private int afterSaleDays;



    /**
     * 创建订单（按店铺拆单）
     * @param req
     * @return
     */
    @Transactional
    @Override
    public OrderCreateBatchVO createOrder(OrderCreateDTO req, Long userId) {
        return lockExecutor.withLock(
                LockKeys.orderCreate(userId),
                0,              // 不等待，抢不到立即失败
                10_000,         // 租期 10 秒
                () -> doCreateOrder(req, userId));
    }

    // 创建订单（按店铺拆单）
    private OrderCreateBatchVO doCreateOrder(OrderCreateDTO req, Long userId) {
        // 1. 校验商品并按商家分组（一个商家一个子订单）
        Map<Long, List<OrderItemDTO>> itemsByMerchant = new LinkedHashMap<>();
        Map<Long, Sku> skuMap = new HashMap<>();
        Map<Long, Spu> spuMap = new HashMap<>();
        for (OrderItemDTO item : req.getItems()) {
            Sku sku = skuMapper.selectSkuById(item.getSkuId());
            if (sku == null || Integer.valueOf(1).equals(sku.getDeletedFlag())) {
                throw new BaseException(ErrorCode.SKU_NOT_EXIST);
            }
            Spu spu = spuMapper.getSpuById(sku.getSpuId());
            if (spu == null) {
                throw new BaseException(ErrorCode.SPU_NOT_EXIST);
            }
            if (Integer.valueOf(1).equals(spu.getDeletedFlag())) {
                throw new BaseException(ErrorCode.SPU_NOT_SALE);
            }
            skuMap.put(sku.getId(), sku);
            spuMap.put(spu.getId(), spu);
            itemsByMerchant.computeIfAbsent(spu.getMerchantId(), k -> new ArrayList<>()).add(item);
        }
        itemsByMerchant.keySet().forEach(merchantGuard::ensureActive);
        // 2. 跨店铺结算暂不支持优惠券
        if (req.getUserCouponId() != null && itemsByMerchant.size() > 1) {
            throw new BaseException(ErrorCode.COUPON_NOT_SUPPORT_CROSS_SHOP);
        }
        // 3. 一次性预占全部库存
        if (skuMapper.lockStock(req.getItems()) != req.getItems().size()) {
            throw new BaseException(ErrorCode.SKU_NOT_ENOUGH);
        }
        // 4. 校验收货地址
        UserAddress userAddress = addressMapper.selectById(req.getAddressId());
        if (userAddress == null) {
            throw new BaseException(ErrorCode.USER_ADDRESS_NOT_EXIST);
        }
        // 5. 按商家创建子订单
        List<OrderCreateVO> orders = new ArrayList<>();
        BigDecimal totalPayableAmount = BigDecimal.ZERO;
        for (Map.Entry<Long, List<OrderItemDTO>> entry : itemsByMerchant.entrySet()) {
            OrderCreateVO orderVO = createSingleOrder(
                    entry.getKey(), entry.getValue(), userAddress, userId,
                    req.getUserCouponId(), skuMap, spuMap);
            orders.add(orderVO);
            totalPayableAmount = totalPayableAmount.add(orderVO.getPayableAmount());
        }
        // 6. 全部子订单创建成功后统一清理购物车（直接购买时购物车可能没有对应条目，删除 0 行属正常）
        List<Long> skuIds = req.getItems().stream()
                .map(OrderItemDTO::getSkuId)
                .distinct()
                .toList();
        cartMapper.deleteCartItemsByUserIdAndSkuIds(userId, skuIds);
        // 7. 返回本次结算批次
        return OrderCreateBatchVO.builder()
                .tradeNo(String.valueOf(snowflakeIdGenerator.nextId()))
                .orders(orders)
                .totalPayableAmount(totalPayableAmount.setScale(2, RoundingMode.HALF_UP))
                .build();
    }

    /**
     * 创建单个店铺的子订单
     */
    private OrderCreateVO createSingleOrder(Long merchantId,
                                            List<OrderItemDTO> items,
                                            UserAddress userAddress,
                                            Long userId,
                                            Long userCouponId,
                                            Map<Long, Sku> skuMap,
                                            Map<Long, Spu> spuMap) {
        Order order = new Order();
        order.setOrderNo(String.valueOf(snowflakeIdGenerator.nextId()));
        order.setUserId(userId);
        order.setMerchantId(merchantId);
        order.setAddressId(userAddress.getId());
        order.setReceiverName(userAddress.getReceiverName());
        order.setReceiverPhone(userAddress.getReceiverPhone());
        order.setReceiverAddress(userAddress.getProvince() + userAddress.getCity()
                + userAddress.getDistrict() + userAddress.getDetail());

        BigDecimal totalAmount = BigDecimal.ZERO;
        for (OrderItemDTO item : items) {
            Sku sku = skuMap.get(item.getSkuId());
            totalAmount = totalAmount.add(sku.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                    .setScale(2, RoundingMode.HALF_UP);
        }
        order.setTotalAmount(totalAmount);

        // 优惠券只在单店铺结算时使用
        if (userCouponId != null) {
            UserCoupon userCoupon = couponMapper.selectUserCouponById(userCouponId);
            if (userCoupon == null) {
                throw new BaseException(ErrorCode.COUPON_NOT_EXIST);
            }
            if (userCoupon.getStatus() == 1) {
                throw new BaseException(ErrorCode.COUPON_USED);
            }
            if (userCoupon.getStatus() == 2) {
                throw new BaseException(ErrorCode.COUPON_EXPIRED);
            }
            Coupon coupon = couponMapper.selectById(userCoupon.getCouponId(), LocalDateTime.now());
            if (coupon == null) {
                throw new BaseException(ErrorCode.COUPON_EXPIRED);
            }
            CouponDiscountCalculator.Result result =
                    CouponDiscountCalculator.calculate(coupon, totalAmount);
            if (!result.conditionMet()) {
                throw new BaseException(ErrorCode.COUPON_CONDITION_NOT_MEET);
            }
            order.setDiscountAmount(result.discountAmount());
        } else {
            order.setDiscountAmount(BigDecimal.ZERO);
        }

        // 运费：同一店铺内全部包邮则为 0，否则取不包邮商品中最高的固定运费
        List<Spu> orderSpus = new ArrayList<>();
        for (OrderItemDTO item : items) {
            Spu spu = spuMap.get(skuMap.get(item.getSkuId()).getSpuId());
            if (spu != null) {
                orderSpus.add(spu);
            }
        }
        BigDecimal shippingFee = ShippingFeeCalculator.calculate(orderSpus);
        order.setShippingFee(shippingFee);
        order.setPayableAmount(order.getTotalAmount().subtract(order.getDiscountAmount())
                .add(shippingFee).setScale(2, RoundingMode.HALF_UP));
        order.setPaymentId(null);
        order.setGrouponInstanceId(null);
        order.setStatus(0);
        order.setCancelType(null);
        order.setPaidAt(null);
        order.setCompletedAt(null);
        if (orderMapper.insert(order) != 1) {
            throw new BaseException(ErrorCode.ORDER_CREATE_FAILED);
        }
        if (order.getDiscountAmount() != null && order.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
            // 修改优惠券的状态
            UserCoupon userCouponDb = UserCoupon.builder()
                    .orderId(order.getId())
                    .status(1)
                    .usedAt(LocalDateTime.now())
                    .id(userCouponId)
                    .build();
            if (couponMapper.updateUserCoupon(userCouponDb) != 1) {
                throw new BaseException(ErrorCode.COUPON_USE_FAILED);
            }
        }

        // 插入订单商品项
        List<OrderItem> orderItems = new ArrayList<>();
        for (OrderItemDTO orderItem : items) {
            OrderItem item = new OrderItem();
            item.setOrderId(order.getId());
            item.setSkuId(orderItem.getSkuId());
            Sku skuDB = skuMap.get(orderItem.getSkuId());
            item.setSpuId(skuDB.getSpuId());
            Spu spu = spuMap.get(skuDB.getSpuId());
            item.setTitle(spu.getTitle());
            item.setSpecs(skuDB.getSpecs());
            item.setImage(skuDB.getImage() != null && !skuDB.getImage().isBlank()
                    ? skuDB.getImage() : spu.getMainImage());
            item.setPrice(skuDB.getPrice());
            item.setQuantity(orderItem.getQuantity());
            item.setAmount(item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()))
                    .setScale(2, RoundingMode.HALF_UP));
            orderItems.add(item);
        }
        if (orderMapper.insertOrderItems(orderItems) != items.size()) {
            throw new BaseException(ErrorCode.ORDER_ITEMS_CREATE_FAILED);
        }

        LocalDateTime expireDateTime = LocalDateTime.now().plusMinutes(PAY_TIMEOUT_MINUTES);
        return OrderCreateVO.builder()
                .orderId(order.getId())
                .orderNo(order.getOrderNo())
                .payableAmount(order.getPayableAmount().setScale(2, RoundingMode.HALF_UP))
                .payExpireTime(expireDateTime)
                .build();
    }

    /**
     * 订单结算预览
     * @param orderPreviewDTO
     * @return
     */
    @Override
    public OrderPreviewVO previewOrder(OrderPreviewDTO orderPreviewDTO) {
        // orderPreviewReq中包含 商品规格id和数量的数组，以及用户优惠券id（可能为null）
        // 1、计算订单总金额 totalAmount，并按店铺汇总商品用于计算运费
        OrderPreviewVO orderPreviewVO = new OrderPreviewVO();
        BigDecimal totalAmount = BigDecimal.ZERO;
        Map<Long, List<Spu>> spusByMerchant = new LinkedHashMap<>();
        for (OrderItemDTO item : orderPreviewDTO.getItems()) {
            Long skuId = item.getSkuId();
            Integer quantity = item.getQuantity();
            Sku sku = skuMapper.selectSkuById(skuId);
            totalAmount = totalAmount.add(sku.getPrice().setScale(2, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(quantity)));
            Spu spu = spuMapper.getSpuById(sku.getSpuId());
            if (spu != null) {
                spusByMerchant.computeIfAbsent(spu.getMerchantId(), k -> new ArrayList<>()).add(spu);
            }
        }
        BigDecimal payableAmount = totalAmount;
        // 填充totalAmount字段
        orderPreviewVO.setTotalAmount(totalAmount);
        // 2.计算优惠总额 discountAmount
        if (orderPreviewDTO.getUserCouponId() != null) {
            // 判断用户的优惠券是否过期，如果过期则不能使用
            Long userCouponId = orderPreviewDTO.getUserCouponId();
            UserCoupon userCoupon = couponMapper.selectUserCouponById(userCouponId);
            if (userCoupon == null) {
                throw new BaseException(ErrorCode.COUPON_NOT_EXIST);
            }
            if (userCoupon.getStatus() == 1) {
                throw new BaseException(ErrorCode.COUPON_USED);
            } else if (userCoupon.getStatus() == 2) {
                throw new BaseException(ErrorCode.COUPON_EXPIRED);
            }
            Coupon coupon = couponMapper.selectById(userCoupon.getCouponId(), LocalDateTime.now());
            if (coupon == null) {
                throw new BaseException(ErrorCode.COUPON_EXPIRED);
            }
            CouponDiscountCalculator.Result result =
                    CouponDiscountCalculator.calculate(coupon, totalAmount);
            if (result.conditionMet()
                    && result.discountAmount().compareTo(BigDecimal.ZERO) > 0) {
                payableAmount = totalAmount.subtract(result.discountAmount())
                        .setScale(2, RoundingMode.HALF_UP);
                // 填充discountAmount字段
                orderPreviewVO.setDiscountAmount(result.discountAmount());
            }
        }
        // 3. 计算运费（按店铺分别计算后汇总）
        BigDecimal shippingFee = BigDecimal.ZERO;
        for (List<Spu> merchantSpus : spusByMerchant.values()) {
            shippingFee = shippingFee.add(ShippingFeeCalculator.calculate(merchantSpus));
        }
        shippingFee = shippingFee.setScale(2, RoundingMode.HALF_UP);
        orderPreviewVO.setShippingFee(shippingFee);
        // 4. 设置实付金额 payableAmount（商品金额 - 优惠 + 运费）
        orderPreviewVO.setPayableAmount(payableAmount.add(shippingFee)
                .setScale(2, RoundingMode.HALF_UP));
        return orderPreviewVO;
    }

    /**
     * 取消待付款订单
     * @param orderId
     */
    @Override
    @Transactional
    public void cancelOrderPendingPayMent(Long orderId, Long userId) {
        Order order = orderMapper.selectOrderById(orderId);
        if (order == null) {
            throw new BaseException(ErrorCode.ORDER_NOT_EXIST);
        }
        // 1.校验订单状态status，是否=0待付款
        if (order.getStatus() != 0) {
            throw new BaseException(ErrorCode.ORDER_NOT_CANCEL);
        }
        // 2.更新订单状态status=4，cancel_type=1
        Order orderDb = Order.builder().id(orderId).cancelType(1).status(4).build();
        if (orderMapper.update(orderDb) != 1) {
            throw new BaseException(ErrorCode.ORDER_CANCEL_FAILED);
        }
        // 3.释放预占库存
        List<OrderItem> orderItems = orderMapper.selectItemsByOrderId(orderId);
        for (OrderItem orderItem : orderItems) {
            skuMapper.releaseLockStock(orderItem.getSkuId(), orderItem.getQuantity());
        }
        // 3.1 秒杀订单：回补秒杀库存（seckill_sku + Redis）
        seckillOrderHook.restoreIfSeckill(orderId);
        // 3.2 团长取消未支付订单：关闭待支付拼团实例；团员未支付不占名额，无需减人数
        if (order.getGrouponInstanceId() != null) {
            GrouponInstance instance = grouponMapper.selectGrouponInstanceById(order.getGrouponInstanceId());
            if (instance != null && instance.getStatus() == 4
                    && instance.getLeaderUserId().equals(userId)) {
                grouponMapper.closePendingInstance(instance.getId());
            }
        }
        // 4.退还优惠券(将优惠券状态改为未使用，status=0, used_at=null, order_id = null)
        // 判断是否使用了优惠券（秒杀订单的优惠来自秒杀价差，不存在用户券，不能直接按优惠金额退款）
        if (order.getDiscountAmount() != null && order.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
            UserCoupon usedCoupon = couponMapper.selectUserCouponByUserIdAndOrderId(userId, orderId);
            if (usedCoupon != null) {
                UserCoupon userCoupon = UserCoupon.builder().userId(userId).orderId(orderId).status(0).usedAt(null).build();
                if (couponMapper.updateUserCouponStatusAndUsedAt(userCoupon) != 1) {
                    throw new BaseException(ErrorCode.COUPON_RETURN_FAILED);
                }
            }
        }
        // 5.保留 order_item 作为订单快照，取消后订单卡片仍能回显商品和图片
    }

    /**
     * 获取订单支付倒计时
     * @param id
     * @return
     */
    @Override
    public CountdownVO getCountdown(Long id) {
        Order order = orderMapper.selectOrderById(id);
        if (order == null) {
            throw new BaseException(ErrorCode.ORDER_NOT_EXIST);
        }
        Integer status = order.getStatus();
        if (status != 0) {
            // status != 0, 截止日期返回null
            CountdownVO result = CountdownVO.builder().status(status).payExpireTime(null).build();
            return result;
        }
        LocalDateTime createdAt = order.getCreatedAt();
        LocalDateTime payExpireTime = createdAt.plusMinutes(PAY_TIMEOUT_MINUTES);
        CountdownVO result = CountdownVO.builder().status(status).payExpireTime(payExpireTime).build();
        return result;
    }

    /**
     * 订单支付
     * @param id
     * @return
     */
    @Override
    @Transactional
    public PayVO orderPay(Long id, Long userId) {
        return doPay(id, userId);
    }

    /**
     * 批量支付订单（按店铺拆单后一次收银台支付）
     */
    @Override
    @Transactional
    public PayBatchVO payBatch(List<Long> orderIds, Long userId) {
        if (orderIds == null || orderIds.isEmpty()) {
            throw new BaseException(ErrorCode.PARAM_ERROR);
        }
        List<Long> distinctOrderIds = orderIds.stream().distinct().toList();
        List<PayVO> payments = new ArrayList<>();
        BigDecimal totalPaidAmount = BigDecimal.ZERO;
        for (Long orderId : distinctOrderIds) {
            PayVO payVO = doPay(orderId, userId);
            payments.add(payVO);
            totalPaidAmount = totalPaidAmount.add(payVO.getPaidAmount());
        }
        return PayBatchVO.builder()
                .payments(payments)
                .totalPaidAmount(totalPaidAmount.setScale(2, RoundingMode.HALF_UP))
                .build();
    }

    /**
     * 支付成功后的订单状态：普通订单待发货；拼团订单待成团，成团后转待发货
     */
    private Integer resolvePaidOrderStatus(Order order, Long userId) {
        Long instanceId = order.getGrouponInstanceId();
        if (instanceId == null) {
            return 1;
        }
        GrouponInstance instance = grouponMapper.selectGrouponInstanceById(instanceId);
        if (instance == null) {
            throw new BaseException(ErrorCode.GROUPON_INSTANCE_NOT_EXIST);
        }
        GrouponDefine define = grouponMapper.selectGrouponDefineById(instance.getDefineId());
        if (define == null) {
            throw new BaseException(ErrorCode.GROUPON_DEFINE_NOT_EXIST);
        }
        LocalDateTime now = LocalDateTime.now();
        if (instance.getStatus() == 4) {
            // 团长支付：激活拼团，成团倒计时从支付成功开始
            if (grouponMapper.activatePendingInstance(instanceId,
                    now.plusHours(define.getExpireHours())) != 1) {
                throw new BaseException(ErrorCode.GROUPON_INSTANCE_STATUS_FALSE);
            }
            instance = grouponMapper.selectGrouponInstanceById(instanceId);
            if (instance.getCurrentCount() >= instance.getTargetCount()) {
                grouponMapper.updateGrouponInstanceStatus(instanceId, 1);
                return 1;
            }
            return 6;
        }
        if (instance.getStatus() != 0) {
            throw new BaseException(ErrorCode.GROUPON_INSTANCE_STATUS_FALSE);
        }
        if (instance.getExpireAt().isBefore(now)) {
            throw new BaseException(ErrorCode.GROUPON_INSTANCE_EXPIRED);
        }
        // 团员支付：占用一个拼团名额
        if (grouponMapper.addGrouponInstanceCurrentCount(instanceId) != 1) {
            throw new BaseException(ErrorCode.GROUPON_INSTANCE_COUNT_ENOUGH);
        }
        GrouponInstance updated = grouponMapper.selectGrouponInstanceById(instanceId);
        if (updated.getStatus() == 1) {
            // 刚好成团：所有已支付待成团订单转为待发货
            orderMapper.updateOrdersStatusByInstanceIdAndStatus(instanceId, 6, 1);
            notifyGrouponSuccess(instanceId);
            return 1;
        }
        return 6;
    }

    /**
     * 拼团成团后批量发送站内通知
     * <p>通知对象为该拼团实例下已支付（待发货）订单的买家；单条通知失败只记日志，不影响其它买家</p>
     *
     * @param instanceId 拼团实例 ID
     */
    private void notifyGrouponSuccess(Long instanceId) {
        for (Order paidOrder : orderMapper.selectOrdersByInstanceIdAndStatus(instanceId, 1)) {
            try {
                pushNotificationService.send(
                        paidOrder.getUserId(),
                        NotificationType.GROUPON.getType(),
                        "拼团成功",
                        "已成团，等待发货",
                        NotificationType.GROUPON.getBizType(),
                        instanceId);
            } catch (Exception e) {
                log.warn("发送拼团成功通知失败, userId={}", paidOrder.getUserId(), e);
            }
        }
    }

    /**
     * 支付单个订单（单个支付与批量支付共用）
     */
    private PayVO doPay(Long id, Long userId) {
        // 1.检查待付款时间是否超时：必须在加行锁前判断，超时订单委托超时关闭服务以独立事务完成关闭，
        //   避免直接抛异常回滚事务后预占库存、秒杀库存与购买资格、优惠券泄漏
        Order snapshot = orderMapper.selectOrderById(id);
        if (snapshot == null || !snapshot.getUserId().equals(userId)) {
            throw new BaseException(ErrorCode.ORDER_NOT_EXIST);
        }
        if (snapshot.getStatus() == 0
                && LocalDateTime.now().isAfter(snapshot.getCreatedAt().plusMinutes(PAY_TIMEOUT_MINUTES))) {
            orderTimeoutService.closeOne(id);
            throw new BaseException(ErrorCode.ORDER_PAY_TIME_OUT);
        }
        // 加行锁：同一订单的并发支付在此串行化，避免重复生成支付单
        Order order = orderMapper.selectOrderByIdForUpdate(id);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BaseException(ErrorCode.ORDER_NOT_EXIST);
        }
        // 只有待付款订单可以支付
        if (order.getStatus() != 0) {
            throw new BaseException(ErrorCode.ORDER_STATUS_ERROR);
        }
        // 2.扣减账户余额并记录流水（余额不足直接失败，事务回滚）
        BigDecimal payableAmount = order.getPayableAmount().setScale(2, RoundingMode.HALF_UP);
        balanceService.deduct(userId, payableAmount, BalanceService.TYPE_PAY,
                BalanceService.BIZ_ORDER, id, "订单支付");
        // 3.往payment表插入支付记录
        Payment payment = Payment.builder()
                .paymentNo("P" + (snowflakeIdGenerator.nextId()))
                .orderId(id)
                .userId(userId)
                .amount(payableAmount)
                .channel("余额支付")
                .status(1)
                .paidAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .build();
        if (paymentMapper.insert(payment) != 1) {
            throw new BaseException(ErrorCode.PAYMENT_CREATE_FAILED);
        }
        // 4.拼团订单支付成功后进入待成团，普通订单进入待发货
        Integer paidStatus = resolvePaidOrderStatus(order, userId);
        Order build = Order.builder().id(id).status(paidStatus).userId(userId).build();
        if (orderMapper.update(build) != 1) {
            throw new BaseException(ErrorCode.ORDER_STATUS_UPDATE_FAILED);
        }
        // 5.扣减库存跟释放预占库存
        // 秒杀库存在活动创建时已从普通 SKU 划走，秒杀下单也未预占原 SKU 库存，支付时不能再扣减普通库存
        if (!seckillOrderHook.isSeckillOrder(id)) {
            List<OrderItem> orderItems = orderMapper.selectItemsByOrderId(id);
            for (OrderItem orderItem : orderItems) {
                if (skuMapper.reduceStockAndLockStock(orderItem.getSkuId(), orderItem.getQuantity()) != 1) {
                    throw new BaseException(ErrorCode.SKU_NOT_ENOUGH);
                }
            }
        }
        try {
            String content = paidStatus == 6
                    ? String.format("订单：「%s」，您已支付，等待拼团成功", order.getOrderNo())
                    : String.format("订单：「%s」，您已支付，请等待发货", order.getOrderNo());
            pushNotificationService.send(
                    userId,
                    NotificationType.ORDER.getType(),
                    "支付成功",
                    content,
                    NotificationType.ORDER.getBizType(),
                    id);
        } catch (Exception e) {
            log.warn("发送站内订单消息失败: userId={}", userId, e);
        }
        return PayVO.builder()
                .orderId(id)
                .paymentId(payment.getId())
                .paymentNo(payment.getPaymentNo())
                .paidAmount(payment.getAmount())
                .build();
    }

    /**
     * 获取订单列表
     * @param status
     * @param page
     * @param size
     * @return
     */
    @Override
    public PageResult<OrderCard> getOrderList(Integer status, Integer page, Integer size, Long userId) {
        // 1.启动分页
        PageHelper.startPage(page, size, true);
        // 2.查询订单列表
        List<OrderCard> orderList = orderMapper.selectOrderList(userId, status, null, null, null);
        // 3.包装分页结果
        PageInfo<OrderCard> pageInfo = new PageInfo<>(orderList);
        if (orderList.isEmpty()) {
            PageResult.empty(pageInfo);
        }
        return PageResult.of(pageInfo, orderList);
    }

    /**
     * 获取订单详情
     * @param id
     * @return
     */
    @Override
    public OrderDetail getOrderDetail(Long id, Long userId) {
        OrderDetail orderDetail = orderMapper.selectOrderDetail(userId, null, id);
        if (orderDetail == null) {
            throw new BaseException(ErrorCode.ORDER_NOT_EXIST);
        }
        // 1.补充receiver类字段
        Receiver receiver = orderMapper.selectReceiverByOrderId(id);
        // 2.补充ShipVO类字段
        Shipment shipment = shipmentMapper.selectShipmentByOrderId(id);
        ShipVO shipVO = new ShipVO();
        if (shipment != null) {
            shipVO = ShipVO.builder()
                    .shipmentId(shipment.getId() != null ? shipment.getId() : null)
                    .trackingNo(shipment.getTrackingNo() != null ? shipment.getTrackingNo() : null)
                    .build();
        }
        orderDetail.setShipVO(shipVO);
        orderDetail.setReceiver(receiver != null ? receiver : null);
        fillAfterSaleInfo(orderDetail, id);
        return orderDetail;
    }

    /**
     * 补全已完成订单的售后期限信息：从确认收货时间起算，历史数据缺失时回退使用下单时间；
     * 返回截止时间与是否过期，供前端控制申请退货入口展示，避免与后端校验不一致。
     *
     * @param orderDetail 订单详情
     * @param orderId     订单 ID
     */
    private void fillAfterSaleInfo(OrderDetail orderDetail, Long orderId) {
        if (!Integer.valueOf(3).equals(orderDetail.getStatus())) {
            return;
        }
        LocalDateTime completedAt = orderDetail.getCompletedAt();
        if (completedAt == null) {
            Order order = orderMapper.selectOrderById(orderId);
            completedAt = order == null ? null : order.getCreatedAt();
        }
        if (completedAt == null) {
            return;
        }
        LocalDateTime deadline = completedAt.plusDays(Math.max(0, afterSaleDays));
        orderDetail.setAfterSaleDeadline(deadline);
        orderDetail.setAfterSaleExpired(LocalDateTime.now().isAfter(deadline));
    }

    /**
     * 判断已完成订单是否已超过售后期限
     *
     * @param order 订单
     * @return true 已超过售后期限
     */
    private boolean isAfterSaleExpired(Order order) {
        LocalDateTime completedAt = order.getCompletedAt() != null
                ? order.getCompletedAt() : order.getCreatedAt();
        return completedAt != null
                && LocalDateTime.now().isAfter(completedAt.plusDays(Math.max(0, afterSaleDays)));
    }

    /**
     * 查询订单物流与轨迹
     * @param orderId
     * @param userId
     * @return
     */
    @Override
    @Transactional
    public ShipmentVO getShipment(Long orderId, Long userId) {
        // 查询订单是否存在
        Order order = orderMapper.selectOrderById(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BaseException(ErrorCode.ORDER_NOT_EXIST);
        }
        Shipment shipment = shipmentMapper.selectShipmentByOrderId(orderId);
        List<ShipmentTrack> tracks = shipment == null
                ? Collections.emptyList()
                : shipmentMapper.selectTracksByShipmentId(shipment.getId());
        return shipmentAssembler.build(order, shipment, tracks);
    }

    /**
     * 确认收货
     * @param orderId
     * @param userId
     */
    @Override
    @Transactional
    public void receiveOrder(Long orderId, Long userId) {
        // 校验订单属于当前用户且 status=2待收货
        Order order = orderMapper.selectOrderById(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BaseException(ErrorCode.ORDER_NOT_EXIST);
        }
        if (order.getStatus() != 2) {
            throw new BaseException(ErrorCode.ORDER_STATUS_ERROR);
        }
        orderReceiveService.receive(orderId, false);
    }

    /**
     * 申请退款
     * @param orderId
     * @param refundApplyDTO
     * @param userId
     * @return
     */
    @Override
    @Transactional
    public RefundVO applyRefund(Long orderId, RefundApplyDTO refundApplyDTO, Long userId) {
        // 1. 订单归属与行锁
        Order order = orderMapper.selectOrderByIdForUpdate(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BaseException(ErrorCode.ORDER_NOT_EXIST);
        }
        // 2. 同一订单同一时间只允许一条进行中的退款单
        if (refundMapper.selectRefundIngByOrderId(orderId) != null) {
            throw new BaseException(ErrorCode.REFUND_ALREADY_EXIST);
        }
        List<OrderItem> orderItems = orderMapper.selectItemsByOrderId(orderId);
        if (orderItems.isEmpty()) {
            throw new BaseException(ErrorCode.ORDER_ITEM_NOT_EXIST);
        }

        int refundType;
        BigDecimal amount;
        List<RefundItem> refundItems = new ArrayList<>();

        if (order.getStatus() == 1 || order.getStatus() == 6) {
            // 待发货/待成团：仅退款，整单
            refundType = 1;
            amount = order.getPayableAmount();
        } else if (order.getStatus() == 2 || order.getStatus() == 3) {
            // 已完成订单必须在售后期限内申请，超过后不再允许发起新的售后
            if (order.getStatus() == 3 && isAfterSaleExpired(order)) {
                throw new BaseException(ErrorCode.AFTER_SALE_EXPIRED);
            }
            // 待收货/已完成：退货退款，按商品和数量
            refundType = 2;
            if (refundApplyDTO.getItems() == null || refundApplyDTO.getItems().isEmpty()) {
                throw new BaseException(ErrorCode.PARAM_ERROR, "请选择要退货的商品");
            }

            Map<Long, OrderItem> itemMap = orderItems.stream()
                    .collect(Collectors.toMap(OrderItem::getId, item -> item));
            Set<Long> seen = new HashSet<>();
            int availableQty = 0;
            for (OrderItem item : orderItems) {
                Integer refunded = refundMapper.selectRefundedQuantityByOrderItem(item.getId());
                availableQty += item.getQuantity() - (refunded == null ? 0 : refunded);
            }

            // 按订单明细金额合计作为分摊基数：秒杀/拼团订单的明细金额已是优惠后价格，
            // 用订单原价总额作分母会重复计算优惠导致单价退款明细金额偏小
            BigDecimal goodsAmount = BigDecimal.ZERO;
            for (OrderItem item : orderItems) {
                BigDecimal itemAmount = item.getAmount() != null
                        ? item.getAmount()
                        : item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
                goodsAmount = goodsAmount.add(itemAmount);
            }
            BigDecimal payableAmount = order.getPayableAmount();
            BigDecimal ratio = RefundAmountCalculator.payableRatio(goodsAmount, payableAmount);

            BigDecimal itemRefundSum = BigDecimal.ZERO;
            int selectedQty = 0;
            for (RefundItemDTO dtoItem : refundApplyDTO.getItems()) {
                if (!seen.add(dtoItem.getOrderItemId())) {
                    throw new BaseException(ErrorCode.PARAM_ERROR, "存在重复的退货商品");
                }
                OrderItem orderItem = itemMap.get(dtoItem.getOrderItemId());
                if (orderItem == null) {
                    throw new BaseException(ErrorCode.ORDER_ITEM_NOT_EXIST);
                }
                Integer refunded = refundMapper.selectRefundedQuantityByOrderItem(orderItem.getId());
                int available = orderItem.getQuantity() - (refunded == null ? 0 : refunded);
                if (dtoItem.getQuantity() > available) {
                    throw new BaseException(ErrorCode.PARAM_ERROR,
                            "商品「" + orderItem.getTitle() + "」可退数量不足");
                }
                BigDecimal lineAmount = RefundAmountCalculator.lineRefund(
                        orderItem.getPrice(), dtoItem.getQuantity(), ratio);
                itemRefundSum = itemRefundSum.add(lineAmount);
                selectedQty += dtoItem.getQuantity();
                refundItems.add(RefundItem.builder()
                        .orderItemId(orderItem.getId())
                        .spuId(orderItem.getSpuId())
                        .skuId(orderItem.getSkuId())
                        .title(orderItem.getTitle())
                        .specs(orderItem.getSpecs())
                        .image(orderItem.getImage())
                        .price(orderItem.getPrice())
                        .quantity(dtoItem.getQuantity())
                        .amount(lineAmount)
                        .build());
            }

            BigDecimal refundedAmount = refundMapper.selectRefundedAmountByOrderId(orderId);
            if (refundedAmount == null) {
                refundedAmount = BigDecimal.ZERO;
            }
            BigDecimal remaining = payableAmount.subtract(refundedAmount);
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BaseException(ErrorCode.REFUND_AMOUNT_ERROR);
            }
            // 选择完所有可退数量时，直接退剩余金额，避免优惠分摊四舍五入产生分差
            amount = RefundAmountCalculator.resolve(itemRefundSum, remaining,
                    selectedQty == availableQty);
            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BaseException(ErrorCode.REFUND_AMOUNT_ERROR);
            }
        } else {
            throw new BaseException(ErrorCode.ORDER_NOT_ALLOW_REFUND);
        }

        Refund refund = Refund.builder()
                .refundNo("R" + snowflakeIdGenerator.nextId())
                .orderId(orderId)
                .orderNo(order.getOrderNo())
                .userId(userId)
                .merchantId(order.getMerchantId())
                .paymentId(order.getPaymentId())
                .amount(amount)
                .reasonType(refundApplyDTO.getReasonType())
                .reasonDesc(refundApplyDTO.getReasonDesc())
                .status(0)
                .refundType(refundType)
                .returnStatus(0)
                .appliedAt(LocalDateTime.now())
                .build();
        if (refundMapper.insert(refund) != 1) {
            throw new BaseException(ErrorCode.REFUND_APPLY_FAILED);
        }
        for (RefundItem refundItem : refundItems) {
            refundItem.setRefundId(refund.getId());
            if (refundMapper.insertRefundItem(refundItem) != 1) {
                throw new BaseException(ErrorCode.REFUND_APPLY_FAILED);
            }
        }
        Merchant merchant = merchantMapper.selectMerchantById(order.getMerchantId());
        if (merchant != null) {
            try {
                String title = refundType == 2 ? "买家申请退货退款" : "买家申请仅退款";
                pushNotificationService.send(
                        merchant.getUserId(),
                        NotificationType.ORDER.getType(),
                        title,
                        "订单：「" + order.getOrderNo() + "」，退款金额：" + amount + "元",
                        NotificationType.ORDER.getBizType(),
                        orderId);
            } catch (Exception e) {
                log.warn("发送商家售后申请通知失败: orderId={}", orderId, e);
            }
        }
        return buildRefundVO(refund, refundItems);
    }

    /**
     * 买家填写退货物流
     */
    @Override
    @Transactional
    public void submitReturnShipment(Long refundId, RefundReturnShipDTO dto, Long userId) {
        Refund refund = refundMapper.selectRefundById(refundId);
        if (refund == null || !refund.getUserId().equals(userId)) {
            throw new BaseException(ErrorCode.REFUND_NOT_EXIST);
        }
        if (refund.getRefundType() == null || refund.getRefundType() != 2
                || refund.getStatus() != 1
                || refund.getReturnStatus() == null || refund.getReturnStatus() != 1) {
            throw new BaseException(ErrorCode.REFUND_STATUS_ERROR);
        }
        LocalDateTime now = LocalDateTime.now();
        if (refundMapper.updateReturnShipment(refundId, dto.getCarrier(),
                dto.getTrackingNo(), now) != 1) {
            throw new BaseException(ErrorCode.REFUND_STATUS_UPDATE_FAILED);
        }
        try {
            refundTrackMapper.insertIgnore(RefundTrack.builder()
                    .refundId(refundId)
                    .status(1)
                    .description("买家已寄出退货商品（" + dto.getCarrier() + " " + dto.getTrackingNo() + "）")
                    .happenedAt(now)
                    .build());
        } catch (Exception e) {
            log.warn("写入退货物流首节点失败: refundId={}", refundId, e);
        }
        Merchant merchant = merchantMapper.selectMerchantById(refund.getMerchantId());
        if (merchant != null) {
            try {
                pushNotificationService.send(
                        merchant.getUserId(),
                        NotificationType.ORDER.getType(),
                        "买家已寄回商品",
                        "退货物流：" + dto.getCarrier() + " " + dto.getTrackingNo(),
                        NotificationType.ORDER.getBizType(),
                        refund.getOrderId());
            } catch (Exception e) {
                log.warn("发送退货物流通知失败: refundId={}", refundId, e);
            }
        }
    }

    /**
     * 查询退款单的退货物流轨迹
     * @param refundId
     * @param userId
     * @return
     */
    @Override
    public List<RefundTrack> getRefundTracks(Long refundId, Long userId) {
        Refund refund = refundMapper.selectRefundById(refundId);
        if (refund == null || !refund.getUserId().equals(userId)) {
            throw new BaseException(ErrorCode.REFUND_NOT_EXIST);
        }
        return refundTrackMapper.selectByRefundId(refundId);
    }

    /**
     * 查询订单退款单
     * @param orderId
     * @param userId
     * @return
     */
    @Override
    public PageResult<RefundVO> getRefunds(Long orderId, Long userId) {
        // 1. 判断订单是否属于当前用户
        Order order = orderMapper.selectOrderById(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BaseException(ErrorCode.ORDER_NOT_EXIST);
        }
        // 2. 查询订单退款单
        PageHelper.startPage(1,10);
        List<RefundVO> refundVOs = refundMapper.selectRefundVOsByOrderId(orderId);
        PageInfo<RefundVO> pageInfo = new PageInfo<>(refundVOs);
        if (refundVOs.isEmpty()) {
            return PageResult.empty(pageInfo);
        }
        for (RefundVO refundVO : refundVOs) {
            enrichRefundVO(refundVO);
        }
        return PageResult.of(pageInfo, refundVOs);
    }

    /**
     * 获取我的退款单列表
     * @param page
     * @param size
     * @param status
     * @return
     */
    @Override
    public PageResult<RefundVO> getMyRefundList(Integer page, Integer size, Integer status, Long userId) {
        PageHelper.startPage(page,size);
        List<RefundVO> refundVOs = refundMapper.selectRefundVOsByStatusAndUserId(status, userId);
        PageInfo<RefundVO> pageInfo = new PageInfo<>(refundVOs);
        if (refundVOs.isEmpty()) {
            return PageResult.empty(pageInfo);
        }
        for (RefundVO refundVO : refundVOs) {
            enrichRefundVO(refundVO);
        }
        return PageResult.of(pageInfo, refundVOs);
    }

    /**
     * 取消退款申请
     * @param refundId
     * @param userId
     */
    @Override
    @Transactional
    public void cancelRefundApply(Long refundId, Long userId) {
        // 1. 判断退款单是否属于当前用户
        Refund refund = refundMapper.selectRefundById(refundId);
        if (refund == null || !refund.getUserId().equals(userId)) {
            throw new BaseException(ErrorCode.REFUND_NOT_EXIST);
        }
        // 2. 待商家处理可以撤销；商家已同意退货且买家尚未寄回时也可以取消退货
        boolean canCancelApply = refund.getStatus() != null && refund.getStatus() == 0;
        boolean canCancelApprovedReturn = refund.getStatus() != null && refund.getStatus() == 1
                && refund.getRefundType() != null && refund.getRefundType() == 2
                && refund.getReturnStatus() != null && refund.getReturnStatus() == 1;
        if (!canCancelApply && !canCancelApprovedReturn) {
            throw new BaseException(ErrorCode.REFUND_STATUS_ERROR);
        }
        int updated = canCancelApply
                ? refundMapper.updateRefundStatusById(refundId, 4, LocalDateTime.now())
                : refundMapper.cancelApprovedReturn(refundId);
        if (updated != 1) {
            throw new BaseException(ErrorCode.REFUND_CANCEL_FAILED);
        }
    }

    /**
     * 退款单实体转换为退款单 VO，同时翻译退款状态与退货状态文案
     *
     * @param refund 退款单实体
     * @param items  退款商品明细，整单退款时为空列表
     * @return 退款单 VO
     */
    private RefundVO buildRefundVO(Refund refund, List<RefundItem> items) {
        return RefundVO.builder()
                .refundId(refund.getId())
                .refundNo(refund.getRefundNo())
                .orderId(refund.getOrderId())
                .orderNo(refund.getOrderNo())
                .amount(refund.getAmount())
                .status(refund.getStatus())
                .statusText(refundStatusText(refund.getStatus(), refund.getRefundType(), refund.getReturnStatus()))
                .reasonType(refund.getReasonType())
                .reasonDesc(refund.getReasonDesc())
                .rejectReason(refund.getRejectReason())
                .refundType(refund.getRefundType())
                .returnStatus(refund.getReturnStatus())
                .returnStatusText(returnStatusText(refund.getReturnStatus()))
                .returnCarrier(refund.getReturnCarrier())
                .returnTrackingNo(refund.getReturnTrackingNo())
                .returnShippedAt(refund.getReturnShippedAt())
                .returnReceiver(refund.getReturnReceiver())
                .returnPhone(refund.getReturnPhone())
                .returnAddress(refund.getReturnAddress())
                .receivedAt(refund.getReceivedAt())
                .items(items)
                .appliedAt(refund.getAppliedAt())
                .auditedAt(refund.getAuditedAt())
                .refundedAt(refund.getRefundedAt())
                .build();
    }

    /**
     * 补全退款单 VO：翻译状态文案并回填退款商品明细（列表接口使用）
     *
     * @param vo 退款单 VO
     */
    private void enrichRefundVO(RefundVO vo) {
        vo.setStatusText(refundStatusText(vo.getStatus(), vo.getRefundType(), vo.getReturnStatus()));
        vo.setReturnStatusText(returnStatusText(vo.getReturnStatus()));
        vo.setItems(refundMapper.selectRefundItemsByRefundId(vo.getRefundId()));
    }

    /**
     * 计算退款单展示状态文案（优先展示退货退款流程节点）
     * <p>退货退款（refundType=2）且退款中（status=1）时，按退货状态细分为「待买家寄回」「退货中」，
     * 其它情况回落到通用退款状态文案</p>
     *
     * @param status       退款单状态
     * @param refundType   退款类型：1=仅退款，2=退货退款
     * @param returnStatus 退货状态
     * @return 状态文案
     */
    private String refundStatusText(Integer status, Integer refundType, Integer returnStatus) {
        if (refundType != null && refundType == 2 && status != null && status == 1) {
            if (returnStatus != null && returnStatus == 1) {
                return "待买家寄回";
            }
            if (returnStatus != null && returnStatus == 2) {
                return "退货中";
            }
        }
        return refundStatusText(status);
    }

    /**
     * 退货状态文案转换，未进入退货流程（null 或 0）时返回空串
     *
     * @param returnStatus 退货状态：1=待买家寄回，2=买家已寄回，3=商家已收货
     * @return 退货状态文案
     */
    private String returnStatusText(Integer returnStatus) {
        if (returnStatus == null || returnStatus == 0) {
            return "";
        }
        return switch (returnStatus) {
            case 1 -> "待买家寄回";
            case 2 -> "买家已寄回";
            case 3 -> "商家已收货";
            default -> "";
        };
    }


    // 售后退款状态文案
    private String refundStatusText(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case 0 -> "待商家处理";
            case 1 -> "退款中";
            case 2 -> "退款成功";
            case 3 -> "商家拒绝";
            case 4 -> "用户撤销";
            default -> "未知";
        };
    }
}
