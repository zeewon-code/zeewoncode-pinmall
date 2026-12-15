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

@Service
@Slf4j
public class RefundServiceImpl implements RefundService {

    @Autowired
    private RefundMapper refundMapper;
    @Autowired
    private MerchantMapper merchantMapper;
    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private SkuMapper skuMapper;
    @Autowired
    private SpuMapper spuMapper;
    @Autowired
    private PaymentMapper paymentMapper;
    @Autowired
    private CouponMapper couponMapper;
    @Autowired
    private GrouponMapper grouponMapper;
    @Autowired
    private GrouponExpireService grouponExpireService;
    @Autowired
    private PushNotificationService pushNotificationService;
    @Autowired
    private BalanceService balanceService;
    @Autowired
    private SeckillOrderHook seckillOrderHook;
    @Autowired
    private RefundTrackMapper refundTrackMapper;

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

    private void enrichRefundVO(RefundVO vo) {
        vo.setStatusText(refundStatusText(vo.getStatus(), vo.getRefundType(), vo.getReturnStatus()));
        vo.setReturnStatusText(returnStatusText(vo.getReturnStatus()));
        vo.setItems(refundMapper.selectRefundItemsByRefundId(vo.getRefundId()));
    }

    private String refundStatusText(Integer status, Integer refundType, Integer returnStatus) {
        if (refundType != null && refundType == 2 && status != null && status == 1) {
            if (returnStatus != null && returnStatus == 1) return "待买家寄回";
            if (returnStatus != null && returnStatus == 2) return "退货中";
        }
        return refundStatusText(status);
    }

    private String returnStatusText(Integer returnStatus) {
        if (returnStatus == null || returnStatus == 0) return "";
        return switch (returnStatus) {
            case 1 -> "待买家寄回";
            case 2 -> "买家已寄回";
            case 3 -> "商家已收货";
            default -> "";
        };
    }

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
