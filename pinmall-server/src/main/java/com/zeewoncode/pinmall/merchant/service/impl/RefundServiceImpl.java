package com.zeewoncode.pinmall.merchant.service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.constant.NotificationType;
import com.zeewoncode.pinmall.dto.RefundApproveDTO;
import com.zeewoncode.pinmall.entity.*;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.merchant.service.RefundService;
import com.zeewoncode.pinmall.mapper.*;
import com.zeewoncode.pinmall.task.GrouponExpireService;
import com.zeewoncode.pinmall.task.PushNotificationService;
import com.zeewoncode.pinmall.support.BalanceService;
import com.zeewoncode.pinmall.support.SeckillOrderHook;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.RefundVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 商家端售后（退款/退货退款）处理服务：
 * 负责售后单列表与详情轨迹、同意/拒绝退款、确认收到退货，以及退款成功后的
 * 余额退款、库存回补、销量扣回、订单关闭、优惠券退回等收尾逻辑。
 */
@Service
@Slf4j
public class RefundServiceImpl implements RefundService {

    /** 退款数据访问 */
    @Autowired
    private RefundMapper refundMapper;
    /** 店铺数据访问 */
    @Autowired
    private MerchantMapper merchantMapper;
    /** 订单数据访问 */
    @Autowired
    private OrderMapper orderMapper;
    /** 商品规格数据访问 */
    @Autowired
    private SkuMapper skuMapper;
    /** 商品数据访问 */
    @Autowired
    private SpuMapper spuMapper;
    /** 支付单数据访问 */
    @Autowired
    private PaymentMapper paymentMapper;
    /** 优惠券数据访问 */
    @Autowired
    private CouponMapper couponMapper;
    /** 拼团活动数据访问 */
    @Autowired
    private GrouponMapper grouponMapper;
    /** 拼团过期处理服务 */
    @Autowired
    private GrouponExpireService grouponExpireService;
    /** 站内消息推送服务 */
    @Autowired
    private PushNotificationService pushNotificationService;
    /** 账户余额服务 */
    @Autowired
    private BalanceService balanceService;
    /** 秒杀订单钩子 */
    @Autowired
    private SeckillOrderHook seckillOrderHook;
    /** 售后轨迹数据访问 */
    @Autowired
    private RefundTrackMapper refundTrackMapper;

    /**
     * 分页查询当前商家的售后单。
     * 非商家身份直接返回空分页；status 为空表示不限状态。
     * 查询结果会补充状态文案、退货状态文案与售后商品明细。
     *
     * @param page   页码
     * @param size   每页条数
     * @param status 售后单状态过滤，可为空
     * @param userId 当前登录用户 ID
     * @return 售后单分页数据
     */
    @Override
    public PageResult<RefundVO> listRefunds(Integer page, Integer size, Integer status, Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) return PageResult.empty(new PageInfo());
        PageHelper.startPage(page, size);
        List<RefundVO> refundVOList = refundMapper.selectRefundVOsByStatusAndMerchantId(status, merchant.getId());
        PageInfo<RefundVO> pageInfo = new PageInfo<>(refundVOList);
        if (refundVOList.isEmpty()) {
            return PageResult.empty(pageInfo);
        }
        for (RefundVO refundVO : refundVOList) {
            enrichRefundVO(refundVO);
        }
        return PageResult.of(pageInfo, refundVOList);
    }

    /**
     * 商家同意售后申请。
     * 仅能处理本店铺、状态为 0（待商家处理）的售后单。
     * 退货退款（refundType=2）需填写退货收货人/电话/地址，同意后进入等待买家寄回的状态；
     * 仅退款则直接走退款完成流程。
     *
     * @param refundId 售后单 ID
     * @param dto      审批参数，退货退款时携带退货收货信息
     * @param userId   当前登录用户 ID
     */
    @Override
    @Transactional
    public void approveRefund(Long refundId, RefundApproveDTO dto, Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) throw new BaseException(ErrorCode.CURRENT_USER_IDENTITY_NOT_BUSINESS);
        Refund refund = refundMapper.selectRefundById(refundId);
        if (refund == null || !refund.getMerchantId().equals(merchant.getId())) {
            throw new BaseException(ErrorCode.REFUND_NOT_EXIST);
        }
        if (refund.getStatus() != 0) {
            throw new BaseException(ErrorCode.REFUND_STATUS_ERROR);
        }
        Order orderDb = orderMapper.selectOrderById(refund.getOrderId());
        if (orderDb == null) {
            throw new BaseException(ErrorCode.ORDER_NOT_EXIST);
        }

        if (refund.getRefundType() != null && refund.getRefundType() == 2) {
            // 退货退款：商家同意后等待买家寄回
            if (dto == null
                    || !StringUtils.hasText(dto.getReturnReceiver())
                    || !StringUtils.hasText(dto.getReturnPhone())
                    || !StringUtils.hasText(dto.getReturnAddress())) {
                throw new BaseException(ErrorCode.PARAM_ERROR, "请填写完整的退货收货信息");
            }
            if (refundMapper.updateReturnApprove(refundId,
                    dto.getReturnReceiver().trim(),
                    dto.getReturnPhone().trim(),
                    dto.getReturnAddress().trim(),
                    LocalDateTime.now()) != 1) {
                throw new BaseException(ErrorCode.REFUND_STATUS_UPDATE_FAILED);
            }
            try {
                pushNotificationService.send(
                        refund.getUserId(),
                        NotificationType.ORDER.getType(),
                        "商家同意退货",
                        "请将商品寄回：" + dto.getReturnAddress().trim(),
                        NotificationType.ORDER.getBizType(),
                        refund.getOrderId());
            } catch (Exception e) {
                log.warn("发送退货通知失败: refundId={}", refundId, e);
            }
            return;
        }

        completeOnlyRefund(refund, orderDb);
    }

    /**
     * 商家确认收到买家退回的商品，完成退货退款。
     * 前置条件：售后类型为退货退款（refundType=2）、售后状态为退款中（status=1）、
     * 且退货状态为买家已寄回（returnStatus=2）。
     * 完成后写入签收轨迹、原路退回余额并记账；非秒杀订单回补普通 SKU 库存，
     * 已完成订单扣回销量；当订单商品全部退完时关闭订单、更新支付单状态、
     * 回补秒杀库存并退回优惠券。
     *
     * @param refundId 售后单 ID
     * @param userId   当前登录用户 ID
     */
    @Override
    @Transactional
    public void confirmReturnReceipt(Long refundId, Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) throw new BaseException(ErrorCode.CURRENT_USER_IDENTITY_NOT_BUSINESS);
        Refund refund = refundMapper.selectRefundById(refundId);
        if (refund == null || !refund.getMerchantId().equals(merchant.getId())) {
            throw new BaseException(ErrorCode.REFUND_NOT_EXIST);
        }
        if (refund.getRefundType() == null || refund.getRefundType() != 2
                || refund.getStatus() != 1
                || refund.getReturnStatus() == null || refund.getReturnStatus() != 2) {
            throw new BaseException(ErrorCode.REFUND_STATUS_ERROR);
        }
        Order orderDb = orderMapper.selectOrderById(refund.getOrderId());
        if (orderDb == null) {
            throw new BaseException(ErrorCode.ORDER_NOT_EXIST);
        }
        LocalDateTime now = LocalDateTime.now();
        if (refundMapper.confirmReturnReceipt(refundId, now) != 1) {
            throw new BaseException(ErrorCode.REFUND_STATUS_UPDATE_FAILED);
        }
        try {
            refundTrackMapper.insertIgnore(RefundTrack.builder()
                    .refundId(refundId)
                    .status(4)
                    .description("商家已确认收到退货，退款完成")
                    .happenedAt(now)
                    .build());
        } catch (Exception e) {
            log.warn("写入退货物流签收节点失败: refundId={}", refundId, e);
        }
        // 退款金额原路返回买家账户余额并记录流水
        balanceService.add(refund.getUserId(), refund.getAmount(), BalanceService.TYPE_REFUND,
                BalanceService.BIZ_REFUND, refundId, "退货退款");

        List<RefundItem> items = refundMapper.selectRefundItemsByRefundId(refundId);
        boolean seckillRefund = seckillOrderHook.isSeckillOrder(refund.getOrderId());
        for (RefundItem item : items) {
            // 秒杀库存在活动创建时已预留，不在此处回补普通 SKU 库存
            if (!seckillRefund && skuMapper.restoreStock(item.getSkuId(), item.getQuantity()) != 1) {
                throw new BaseException(ErrorCode.SKU_STOCK_RESTORE_FAILED);
            }
            // 已完成订单的销量在确认收货时已经加过，退货签收后扣回
            if (orderDb.getStatus() != null && orderDb.getStatus() == 3) {
                Spu spu = spuMapper.getSpuById(item.getSpuId());
                if (spu != null) {
                    int sales = (spu.getSales() == null ? 0 : spu.getSales()) - item.getQuantity();
                    spu.setSales(Math.max(0, sales));
                    spuMapper.update(spu);
                }
            }
        }

        // 全部商品都退完时关闭订单、更新支付单并退券
        int refundedQty = refundMapper.selectRefundedQuantityByOrderId(refund.getOrderId());
        int totalQty = orderMapper.selectItemsByOrderId(refund.getOrderId()).stream()
                .mapToInt(OrderItem::getQuantity)
                .sum();
        if (refundedQty >= totalQty) {
            Order order = Order.builder().id(refund.getOrderId()).status(5).cancelType(4).build();
            if (orderMapper.update(order) != 1) {
                throw new BaseException(ErrorCode.ORDER_STATUS_UPDATE_FAILED);
            }
            if (paymentMapper.updateAlreadyRefundStatusByOrderId(refund.getOrderId(), 3) != 1) {
                throw new BaseException(ErrorCode.PAYMENT_STATUS_UPDATE_FAILED);
            }
            // 秒杀订单：回补秒杀库存并释放购买资格
            seckillOrderHook.restoreIfSeckill(refund.getOrderId());
            // 按订单查券，避免把拼团/秒杀差价误判为优惠券
            restoreCouponIfUsed(refund.getUserId(), refund.getOrderId());
        }

        try {
            pushNotificationService.send(
                    refund.getUserId(),
                    NotificationType.ORDER.getType(),
                    "退货退款成功",
                    "商家已收到退货，退款金额：" + refund.getAmount() + "元",
                    NotificationType.ORDER.getBizType(),
                    refund.getOrderId());
        } catch (Exception e) {
            log.warn("发送退货退款通知失败: refundId={}", refundId, e);
        }
    }

    /**
     * 待发货仅退款：同意后直接退款成功
     */
    private void completeOnlyRefund(Refund refund, Order orderDb) {
        if (refundMapper.updateRefundStatusById(refund.getId(), 2, LocalDateTime.now()) != 1) {
            throw new BaseException(ErrorCode.REFUND_STATUS_UPDATE_FAILED);
        }
        // 退款金额原路返回买家账户余额并记录流水
        balanceService.add(refund.getUserId(), refund.getAmount(), BalanceService.TYPE_REFUND,
                BalanceService.BIZ_REFUND, refund.getId(), "售后退款");
        Order order = Order.builder().id(refund.getOrderId()).status(5).cancelType(4).build();
        if (orderMapper.update(order) != 1) {
            throw new BaseException(ErrorCode.ORDER_STATUS_UPDATE_FAILED);
        }
        List<OrderItem> orderItems = orderMapper.selectItemsByOrderId(refund.getOrderId());
        if (orderItems.isEmpty()) {
            throw new BaseException(ErrorCode.ORDER_ITEM_NOT_EXIST);
        }
        // 秒杀库存在活动创建时已预留，不在此处回补普通 SKU 库存
        if (!seckillOrderHook.isSeckillOrder(refund.getOrderId())) {
            for (OrderItem orderItem : orderItems) {
                if (skuMapper.restoreStock(orderItem.getSkuId(), orderItem.getQuantity()) != 1) {
                    throw new BaseException(ErrorCode.SKU_STOCK_RESTORE_FAILED);
                }
            }
        }
        if (paymentMapper.updateAlreadyRefundStatusByOrderId(refund.getOrderId(), 3) != 1) {
            throw new BaseException(ErrorCode.PAYMENT_STATUS_UPDATE_FAILED);
        }
        // 秒杀订单：回补秒杀库存并释放购买资格
        seckillOrderHook.restoreIfSeckill(refund.getOrderId());
        // 按订单查券，避免把拼团/秒杀差价误判为优惠券
        restoreCouponIfUsed(refund.getUserId(), refund.getOrderId());
        if (orderDb.getGrouponInstanceId() != null) {
            GrouponInstance instance = grouponMapper.selectGrouponInstanceById(orderDb.getGrouponInstanceId());
            if (instance != null && instance.getStatus() == 0) {
                if (instance.getLeaderUserId().equals(refund.getUserId())) {
                    grouponExpireService.failInstance(instance.getId());
                } else {
                    grouponMapper.reduceGrouponInstanceCurrentCount(instance.getId());
                }
            }
        }
        try {
            pushNotificationService.send(
                    refund.getUserId(),
                    NotificationType.ORDER.getType(),
                    "退款成功",
                    "退款金额: " + refund.getAmount() + "元已原路返回",
                    NotificationType.ORDER.getBizType(),
                    refund.getOrderId());
        } catch (Exception e) {
            log.warn("发送站内订单消息失败: userId={}", refund.getUserId(), e);
        }
    }

    /**
     * 订单实际使用过优惠券时才退券，拼团/秒杀订单的差价不计入优惠券。
     */
    private void restoreCouponIfUsed(Long userId, Long orderId) {
        UserCoupon usedCoupon = couponMapper.selectUserCouponByUserIdAndOrderId(userId, orderId);
        if (usedCoupon == null) {
            return;
        }
        UserCoupon userCoupon = UserCoupon.builder()
                .status(0)
                .usedAt(null)
                .userId(userId)
                .orderId(orderId)
                .build();
        if (couponMapper.updateUserCouponStatusAndUsedAt(userCoupon) != 1) {
            throw new BaseException(ErrorCode.COUPON_UPDATE_FAILED);
        }
    }

    /**
     * 商家拒绝售后申请。
     * 仅能处理本店铺、状态为 0（待商家处理）的售后单，拒绝原因会记录并通知买家。
     *
     * @param refundId     售后单 ID
     * @param rejectReason 拒绝原因
     * @param userId       当前登录用户 ID
     */
    @Override
    @Transactional
    public void rejectRefund(Long refundId, String rejectReason, Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) throw new BaseException(ErrorCode.CURRENT_USER_IDENTITY_NOT_BUSINESS);
        Refund refund = refundMapper.selectRefundById(refundId);
        if (refund == null || !refund.getMerchantId().equals(merchant.getId())) {
            throw new BaseException(ErrorCode.REFUND_NOT_EXIST);
        }
        if (refund.getStatus() != 0) throw new BaseException(ErrorCode.REFUND_STATUS_ERROR);
        if (refundMapper.updateRejectReasonById(refundId, rejectReason) != 1)
            throw new BaseException(ErrorCode.REFUND_REJECT_FAILED);
        try {
            pushNotificationService.send(
                    refund.getUserId(),
                    NotificationType.ORDER.getType(),
                    "退款被拒绝",
                    "原因：" + rejectReason,
                    NotificationType.ORDER.getBizType(),
                    refund.getOrderId());
        } catch (Exception e) {
            log.warn("发送站内订单消息失败: userId={}", refund.getUserId(), e);
        }
    }

    /**
     * 补齐售后单视图的展示字段：售后状态文案、退货状态文案与售后商品明细。
     *
     * @param vo 售后单视图
     */
    private void enrichRefundVO(RefundVO vo) {
        vo.setStatusText(refundStatusText(vo.getStatus(), vo.getRefundType(), vo.getReturnStatus()));
        vo.setReturnStatusText(returnStatusText(vo.getReturnStatus()));
        vo.setItems(refundMapper.selectRefundItemsByRefundId(vo.getRefundId()));
    }

    /**
     * 按售后类型细化状态文案：退货退款且处于退款中时，再按退货进度区分「待买家寄回 / 退货中」，
     * 其余情况复用通用的售后状态文案。
     *
     * @param status       售后单状态
     * @param refundType   售后类型，2 表示退货退款
     * @param returnStatus 退货物流状态
     * @return 状态文案
     */
    private String refundStatusText(Integer status, Integer refundType, Integer returnStatus) {
        if (refundType != null && refundType == 2 && status != null && status == 1) {
            if (returnStatus != null && returnStatus == 1) return "待买家寄回";
            if (returnStatus != null && returnStatus == 2) return "退货中";
        }
        return refundStatusText(status);
    }

    /**
     * 退货物流状态文案：1 待买家寄回、2 买家已寄回、3 商家已收货，空值或未知返回空串。
     *
     * @param returnStatus 退货物流状态
     * @return 状态文案
     */
    private String returnStatusText(Integer returnStatus) {
        if (returnStatus == null || returnStatus == 0) return "";
        return switch (returnStatus) {
            case 1 -> "待买家寄回";
            case 2 -> "买家已寄回";
            case 3 -> "商家已收货";
            default -> "";
        };
    }

    /**
     * 通用售后状态文案：0 待商家处理、1 退款中、2 退款成功、3 商家拒绝、4 用户撤销。
     *
     * @param status 售后单状态
     * @return 状态文案，未知状态返回「未知」
     */
    private String refundStatusText(Integer status) {
        if (status == null) return "未知";
        return switch (status) {
            case 0 -> "待商家处理";
            case 1 -> "退款中";
            case 2 -> "退款成功";
            case 3 -> "商家拒绝";
            case 4 -> "用户撤销";
            default -> "未知";
        };
    }

    /**
     * 查询售后单的物流/处理轨迹。
     * 需校验当前用户为商家且售后单属于本店铺，否则抛出异常。
     *
     * @param refundId 售后单 ID
     * @param userId   当前登录用户 ID
     * @return 按时间排列的售后轨迹列表
     */
    @Override
    public List<RefundTrack> getRefundTracks(Long refundId, Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) {
            throw new BaseException(ErrorCode.CURRENT_USER_IDENTITY_NOT_BUSINESS);
        }
        Refund refund = refundMapper.selectRefundById(refundId);
        if (refund == null || !refund.getMerchantId().equals(merchant.getId())) {
            throw new BaseException(ErrorCode.REFUND_NOT_EXIST);
        }
        return refundTrackMapper.selectByRefundId(refundId);
    }
}
