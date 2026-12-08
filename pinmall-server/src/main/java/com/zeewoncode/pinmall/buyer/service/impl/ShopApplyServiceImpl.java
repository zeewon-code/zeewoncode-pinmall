package com.zeewoncode.pinmall.buyer.service.impl;

import com.zeewoncode.pinmall.buyer.service.ShopApplyService;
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
 * C端-开店申请：买家升级为商家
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

    @Override
    @Transactional
    public ShopApplyVO applyShop(ShopApplyDTO shopApplyDTO, Long userId) {
        // 只有买家身份可以申请开店
        User userDb = userMapper.selectById(userId);
        if (userDb.getUserType() != 1) {
            throw new BaseException(ErrorCode.CURRENT_USER_IDENTITY_NOT_USER);
        }
        InfoValidator.validateName(shopApplyDTO.getShopName());
        InfoValidator.validateAvatarUrl(shopApplyDTO.getLogo());
        Merchant merchantDb = merchantMapper.selectMerchantByShopName(shopApplyDTO.getShopName());
        if (merchantDb != null) {
            throw new BaseException(ErrorCode.MERCHANT_NAME_EXIST_ALREADY);
        }
        // 开店后账号会切换为商家身份，未完成订单和处理中的退款将无法在买家端继续处理，因此先拦截
        List<Integer> orderStatusList = List.of(0, 1, 2, 6);
        List<Order> unFinishedOrders = orderMapper.selectOrderListByUserIdAndStatusList(userId, orderStatusList);
        if (unFinishedOrders != null && !unFinishedOrders.isEmpty()) {
            throw new BaseException(ErrorCode.USER_HAS_UNFINISHED_ORDER);
        }
        if (refundMapper.countProcessingRefundByUserId(userId) > 0) {
            throw new BaseException(ErrorCode.USER_HAS_PROCESSING_REFUND);
        }
        Merchant merchant = new Merchant();
        BeanUtils.copyProperties(shopApplyDTO, merchant);
        merchant.setStatus(1);
        merchant.setUserId(userId);
        merchant.setCreatedAt(LocalDateTime.now());
        merchant.setDeletedFlag(0);
        if (merchantMapper.insert(merchant) != 1) {
            throw new BaseException(ErrorCode.MERCHANT_CREATE_FAILED);
        }
        User user = User.builder().id(userId).userType(2).build();
        if (userMapper.updateById(user) != 1) {
            throw new BaseException(ErrorCode.USER_UPDATE_FAILED);
        }
        return ShopApplyVO.builder()
                .merchantId(merchant.getId())
                .shopName(merchant.getShopName())
                .status(merchant.getStatus())
                .build();
    }
}
