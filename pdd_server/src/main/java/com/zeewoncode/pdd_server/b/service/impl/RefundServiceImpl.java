package com.zeewoncode.pdd_server.b.service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.constant.ErrorCode;
import com.zeewoncode.constant.NotificationType;
import com.zeewoncode.entity.*;
import com.zeewoncode.exception.BaseException;
import com.zeewoncode.pdd_server.b.service.RefundService;
import com.zeewoncode.pdd_server.mapper.*;
import com.zeewoncode.pdd_server.task.GrouponExpireService;
import com.zeewoncode.pdd_server.task.PushNotificationService;
import com.zeewoncode.result.PageResult;
import com.zeewoncode.vo.RefundVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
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
    private PaymentMapper paymentMapper;
    @Autowired
    private CouponMapper couponMapper;
    @Autowired
    private GrouponMapper grouponMapper;
    @Autowired
    private GrouponExpireService grouponExpireService;
    @Autowired
    private PushNotificationService pushNotificationService;


    /**
     * 商家退款列表
     * @param page
     * @param size
     * @param status
     * @param userId
     * @return
     */
    @Override
    public PageResult<RefundVO> listRefunds(Integer page, Integer size, Integer status, Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) return PageResult.empty(new PageInfo());
        Long merchantId = merchant.getId();
        PageHelper.startPage(page, size);
        List<RefundVO> refundVOList = refundMapper.selectRefundVOsByStatusAndMerchantId(status, merchantId);
        PageInfo<RefundVO> refundVOPageInfo = new PageInfo<>(refundVOList);
        if (refundVOList.isEmpty()) {
            return PageResult.empty(refundVOPageInfo);
        }
        for (RefundVO refundVO : refundVOList) {
            refundVO.setStatusText(refundStatusText(refundVO.getStatus()));
        }
        return PageResult.of(refundVOPageInfo, refundVOList);
    }

    /**
     * 商家同意退款
     * @param refundId
     * @param userId
     */
    @Override
    @Transactional
    public void approveRefund(Long refundId, Long userId) {
        // 校验当前退款单是否属于该商家
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) throw new BaseException(ErrorCode.CURRENT_USER_IDENTITY_NOT_BUSINESS);
        Refund refund = refundMapper.selectRefundById(refundId);
        if (refund == null) throw new BaseException(ErrorCode.REFUND_NOT_EXIST);
        if (!refund.getMerchantId().equals(merchant.getId())) throw new BaseException(ErrorCode.REFUND_NOT_EXIST);
        // 更新退款单状态
        if (refundMapper.updateRefundStatusById(refundId, 2, LocalDateTime.now()) != 1)
            throw new BaseException(ErrorCode.REFUND_STATUS_UPDATE_FAILED);
        // 更新订单状态
        Order order = Order.builder().id(refund.getOrderId()).status(5).cancelType(4).build();
        if (orderMapper.update(order) != 1)
            throw new BaseException(ErrorCode.ORDER_STATUS_UPDATE_FAILED);
        // 恢复库存
        // 1. 拿到skuId和quantity
        List<OrderItem> orderItems = orderMapper.selectItemsByOrderId(refund.getOrderId());
        if (orderItems.isEmpty()) {
            throw new BaseException(ErrorCode.ORDER_ITEM_NOT_EXIST);
        }
        for (OrderItem orderItem : orderItems) {
            // 2. 更新库存
            Long skuId = orderItem.getSkuId();
            Integer quantity = orderItem.getQuantity();
            if (skuMapper.restoreStock(skuId, quantity) != 1)
                throw new BaseException(ErrorCode.SKU_STOCK_RESTORE_FAILED);
        }
        // 更新支付单状态
        if (paymentMapper.updateAlreadyRefundStatusByOrderId(refund.getOrderId(),3) != 1)
            throw new BaseException(ErrorCode.PAYMENT_STATUS_UPDATE_FAILED);
        // 回退优惠券
        if (order.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
            UserCoupon userCoupon = UserCoupon.builder().status(0).usedAt(null)
                    .userId(userId).orderId(refund.getOrderId()).build();
            if (couponMapper.updateUserCouponStatusAndUsedAt(userCoupon) != 1)
                throw new BaseException(ErrorCode.COUPON_UPDATE_FAILED);
        }
        // 拼团实例当前拼团人数减一（区分团长和团员）
        if (order.getGrouponInstanceId() != null) {
            GrouponInstance instance = grouponMapper.selectGrouponInstanceById(order.getGrouponInstanceId());
            if (instance != null && instance.getStatus() == 0) { // 该团还在拼团中
                if (instance.getLeaderUserId().equals(userId)) {
                    // 团长退款 → 整团失败
                    grouponExpireService.failInstance(instance.getId());
                } else {
                    // 团员退款 → 减少拼团人数
                    grouponMapper.reduceGrouponInstanceCurrentCount(instance.getId());
                }
            }
        }
        try {
            String content = String.format(
                    "退款金额: %s元已原路返回", refund.getAmount().toString());
            pushNotificationService.send(
                    userId,
                    NotificationType.ORDER.getType(),
                    "退款成功",
                    content,
                    NotificationType.ORDER.getBizType(),
                    refund.getOrderId());
        } catch (Exception e) {
            log.warn("发送站内订单消息失败: userId={}", userId, e);
        }
    }

    /**
     * 商家拒绝退款
     * @param refundId
     * @param rejectReason
     * @param userId
     */
    @Override
    public void rejectRefund(Long refundId, String rejectReason, Long userId) {
        // 校验当前退款单是否属于该商家
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) throw new BaseException(ErrorCode.CURRENT_USER_IDENTITY_NOT_BUSINESS);
        Refund refund = refundMapper.selectRefundById(refundId);
        if (refund == null) throw new BaseException(ErrorCode.REFUND_NOT_EXIST);
        if (!refund.getMerchantId().equals(merchant.getId())) throw new BaseException(ErrorCode.REFUND_NOT_EXIST);
        if (refund.getStatus() != 0) throw new BaseException(ErrorCode.REFUND_STATUS_ERROR);
        // 更新退款单
        if (refundMapper.updateRejectReasonById(refundId, rejectReason) != 1)
            throw new BaseException(ErrorCode.REFUND_REJECT_FAILED);
        try {
            String content = String.format("原因：%s", rejectReason);
                    pushNotificationService.send(
                            userId,
                            NotificationType.ORDER.getType(),
                            "退款被拒绝",
                            content,
                            NotificationType.ORDER.getBizType(),
                            refund.getOrderId());
        } catch (Exception e) {
            log.warn("发送站内订单消息失败: userId={}", userId, e);
        }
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
