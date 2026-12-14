package com.zeewoncode.pinmall.buyer.service.impl;

import com.zeewoncode.pinmall.buyer.service.ShopApplyService;
import com.zeewoncode.pinmall.cache.UserAuthCacheService;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.dto.ShopApplyDTO;
import com.zeewoncode.pinmall.entity.Merchant;
import com.zeewoncode.pinmall.entity.Order;
import com.zeewoncode.pinmall.entity.User;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.mapper.MerchantMapper;
import com.zeewoncode.pinmall.mapper.OrderMapper;
import com.zeewoncode.pinmall.mapper.RefundMapper;
import com.zeewoncode.pinmall.mapper.UserMapper;
import com.zeewoncode.pinmall.utils.InfoValidator;
import com.zeewoncode.pinmall.vo.ShopApplyVO;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * C端-开店申请：买家提交申请，管理员审核通过后由买家确认开店
 */
@Service
public class ShopApplyServiceImpl implements ShopApplyService {

    @Autowired
    private MerchantMapper merchantMapper;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private RefundMapper refundMapper;
    @Autowired
    private UserAuthCacheService userAuthCacheService;

    @Override
    @Transactional
    public ShopApplyVO applyShop(ShopApplyDTO shopApplyDTO, Long userId) {
        User userDb = userMapper.selectById(userId);
        if (userDb == null || userDb.getUserType() != 1) {
            throw new BaseException(ErrorCode.CURRENT_USER_IDENTITY_NOT_USER);
        }
        InfoValidator.validateName(shopApplyDTO.getShopName());
        InfoValidator.validateAvatarUrl(shopApplyDTO.getLogo());

        Merchant existing = merchantMapper.selectMerchantByUserId(userId);
        if (existing != null) {
            if (Integer.valueOf(0).equals(existing.getAuditStatus())) {
                throw new BaseException(ErrorCode.MERCHANT_APPLY_PENDING);
            }
            if (Integer.valueOf(1).equals(existing.getAuditStatus())) {
                throw new BaseException(ErrorCode.MERCHANT_APPLY_APPROVED);
            }
        }
        ensureBuyerCanUpgrade(userId);

        Merchant nameOwner = merchantMapper.selectMerchantByShopName(shopApplyDTO.getShopName());
        if (nameOwner != null && !nameOwner.getUserId().equals(userId)) {
            throw new BaseException(ErrorCode.MERCHANT_NAME_EXIST_ALREADY);
        }

        if (existing != null) {
            // 审核被拒绝后允许修改资料重新提交
            Merchant reapply = Merchant.builder()
                    .id(existing.getId())
                    .userId(userId)
                    .shopName(shopApplyDTO.getShopName())
                    .logo(shopApplyDTO.getLogo())
                    .build();
            if (merchantMapper.reapply(reapply) != 1) {
                throw new BaseException(ErrorCode.MERCHANT_CREATE_FAILED);
            }
            return buildApplyVO(merchantMapper.selectMerchantById(existing.getId()), false);
        }

        Merchant merchant = new Merchant();
        BeanUtils.copyProperties(shopApplyDTO, merchant);
        merchant.setAuditStatus(0);
        merchant.setUserId(userId);
        merchant.setCreatedAt(LocalDateTime.now());
        merchant.setDeletedFlag(0);
        if (merchantMapper.insert(merchant) != 1) {
            throw new BaseException(ErrorCode.MERCHANT_CREATE_FAILED);
        }
        return buildApplyVO(merchant, false);
    }

    @Override
    public ShopApplyVO getApplyStatus(Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) {
            return null;
        }
        User userDb = userMapper.selectById(userId);
        return buildApplyVO(merchant, isActivated(userDb));
    }

    @Override
    @Transactional
    public ShopApplyVO activateShop(Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) {
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST);
        }
        if (!Integer.valueOf(1).equals(merchant.getAuditStatus())) {
            throw new BaseException(ErrorCode.MERCHANT_APPLY_NOT_APPROVED);
        }
        User userDb = userMapper.selectById(userId);
        if (userDb == null) {
            throw new BaseException(ErrorCode.USER_NOT_EXIST);
        }
        // 已升级为商家时直接返回，保证重复点击开店幂等
        if (isActivated(userDb)) {
            return buildApplyVO(merchant, true);
        }
        // 等待审核期间可能又产生了新订单或退款，开店前再校验一次
        ensureBuyerCanUpgrade(userId);
        User user = User.builder().id(userId).userType(2).build();
        if (userMapper.updateById(user) != 1) {
            throw new BaseException(ErrorCode.USER_UPDATE_FAILED);
        }
        // 买家升级为商家后清理鉴权缓存，避免旧身份继续生效
        userAuthCacheService.evict(userId);
        return buildApplyVO(merchant, true);
    }

    private boolean isActivated(User user) {
        return user != null && Integer.valueOf(2).equals(user.getUserType());
    }

    /**
     * 开店后账号会切换为商家身份，未完成订单和处理中的退款将无法在买家端继续处理
     */
    private void ensureBuyerCanUpgrade(Long userId) {
        List<Integer> orderStatusList = List.of(0, 1, 2, 6);
        List<Order> orders = orderMapper.selectOrderListByUserIdAndStatusList(userId, orderStatusList);
        if (orders != null && !orders.isEmpty()) {
            throw new BaseException(ErrorCode.USER_HAS_UNFINISHED_ORDER);
        }
        if (refundMapper.countProcessingRefundByUserId(userId) > 0) {
            throw new BaseException(ErrorCode.USER_HAS_PROCESSING_REFUND);
        }
    }

    private ShopApplyVO buildApplyVO(Merchant merchant, boolean activated) {
        return ShopApplyVO.builder()
                .merchantId(merchant.getId())
                .shopName(merchant.getShopName())
                .activated(activated)
                .auditStatus(merchant.getAuditStatus())
                .auditRemark(merchant.getAuditRemark())
                .auditedAt(merchant.getAuditedAt())
                .build();
    }
}
