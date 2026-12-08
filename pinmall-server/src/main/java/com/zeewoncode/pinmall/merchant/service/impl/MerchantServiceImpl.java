package com.zeewoncode.pinmall.merchant.service.impl;

import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.dto.ShopUpdateDTO;
import com.zeewoncode.pinmall.entity.Merchant;
import com.zeewoncode.pinmall.entity.Order;
import com.zeewoncode.pinmall.merchant.service.MerchantService;
import com.zeewoncode.pinmall.cache.MerchantCacheEvictor;
import com.zeewoncode.pinmall.mapper.*;
import com.zeewoncode.pinmall.utils.InfoValidator;
import com.zeewoncode.pinmall.vo.MerchantDashboardVO;
import com.zeewoncode.pinmall.vo.LowStockSkus;
import com.zeewoncode.pinmall.vo.MerchantVO;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;


@Service
public class MerchantServiceImpl implements MerchantService {

    @Autowired
    private MerchantMapper merchantMapper;
    @Autowired
    private SpuMapper spuMapper;
    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private SkuMapper skuMapper;
    @Autowired
    private MerchantCacheEvictor merchantCacheEvictor;



    /**
     * 获取我的店铺信息
     * @return
     */
    @Override
    public MerchantVO getMyShop(Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null)
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST);
        return MerchantVO.builder()
                .id(merchant.getId())
                .shopName(merchant.getShopName())
                .logo(merchant.getLogo())
                .status(merchant.getStatus())
                .userId(merchant.getUserId())
                .build();
    }

    /**
     * 修改店铺信息
     * @param shopUpdateDTO
     */
    @Override
    public void updateShop(ShopUpdateDTO shopUpdateDTO, Long userId) {
        InfoValidator.validateName(shopUpdateDTO.getShopName());
        InfoValidator.validateAvatarUrl(shopUpdateDTO.getLogo());
        Merchant merchantDb = merchantMapper.selectMerchantByShopName(shopUpdateDTO.getShopName());
        if (merchantDb != null && !merchantDb.getUserId().equals(userId))
            throw new BaseException(ErrorCode.MERCHANT_NAME_EXIST_ALREADY);
        Merchant merchant = new Merchant();
        BeanUtils.copyProperties(shopUpdateDTO, merchant);
        merchant.setUserId(userId);
        if (merchantMapper.update(merchant) != 1)
            throw new BaseException(ErrorCode.MERCHANT_UPDATE_FAILED);
        merchantCacheEvictor.evictShopInfo(
                merchantMapper.selectMerchantByUserId(userId).getId());
    }

    /**
     * 修改店铺状态
     * @param status
     */
    @Override
    public void updateShopStatus(Integer status, Long userId) {
        Merchant merchant = Merchant.builder().userId(userId).status(status).build();
        if (merchantMapper.update(merchant) != 1)
            throw new BaseException(ErrorCode.MERCHANT_UPDATE_FAILED);
        Merchant merchantDb = merchantMapper.selectMerchantByUserId(userId);
        merchantCacheEvictor.evictStatusChange(merchantDb.getId());
    }

    /**
     * 商家经营看板
     * @return
     */
    @Override
    public MerchantDashboardVO getMerchantDashboard(Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) {
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST);
        }
        Long merchantId = merchant.getId();
        List<Order> orders = orderMapper.selectOrderByMerchantId(merchantId);
        if (orders == null || orders.isEmpty()) {
            return MerchantDashboardVO.builder()
                    .todaySales(BigDecimal.ZERO)
                    .todayOrderCount(0L)
                    .totalSales(BigDecimal.ZERO)
                    .totalOrderCount(0L)
                    .pendingShipCount(0L)
                    .lowStockSkus(List.of())
                    .build();
        }
        LocalDate today = LocalDate.now();
        Long totalOrderCount = (long) orders.size();
        Long pendingShipCount = orders.stream().filter(order -> Integer.valueOf(1).equals(order.getStatus())).count();
        Long todayOrderCount = orders.stream().filter(order -> order.getCreatedAt().toLocalDate().equals(today)).count();
        List<Order> list = orders.stream().filter(order -> Integer.valueOf(1).equals(order.getStatus())
                || Integer.valueOf(2).equals(order.getStatus())
                || Integer.valueOf(3).equals(order.getStatus()))
                .toList();
        BigDecimal totalSales = list.stream()
                .map(Order::getPayableAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal todaySales = list.stream()
                .filter(order -> order.getCreatedAt() != null
                        && order.getCreatedAt().toLocalDate().equals(today))
                .map(Order::getPayableAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<Long> spuIds = spuMapper.selectIdsByMerchantId(merchantId);
        // lowStockSkus （低库存stock<=10）
        List<LowStockSkus> lowStockSkus = spuIds.isEmpty()
                ? List.of()
                : skuMapper.selectLowStockSkus(spuIds);
        MerchantDashboardVO dashboard = MerchantDashboardVO.builder().todaySales(todaySales).todayOrderCount(todayOrderCount)
                .totalSales(totalSales).totalOrderCount(totalOrderCount)
                .pendingShipCount(pendingShipCount)
                .lowStockSkus(lowStockSkus).build();
        return dashboard;
    }

}
