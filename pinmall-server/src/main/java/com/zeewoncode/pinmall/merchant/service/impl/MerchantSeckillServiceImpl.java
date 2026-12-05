package com.zeewoncode.pinmall.merchant.service.impl;

import com.zeewoncode.pinmall.cache.SeckillStockService;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.dto.SeckillActivityCreateDTO;
import com.zeewoncode.pinmall.dto.SeckillItemCreateDTO;
import com.zeewoncode.pinmall.entity.Merchant;
import com.zeewoncode.pinmall.entity.SeckillActivity;
import com.zeewoncode.pinmall.entity.SeckillSku;
import com.zeewoncode.pinmall.entity.Sku;
import com.zeewoncode.pinmall.entity.Spu;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.mapper.MerchantMapper;
import com.zeewoncode.pinmall.mapper.SeckillActivityMapper;
import com.zeewoncode.pinmall.mapper.SeckillSkuMapper;
import com.zeewoncode.pinmall.mapper.SkuMapper;
import com.zeewoncode.pinmall.mapper.SpuMapper;
import com.zeewoncode.pinmall.merchant.service.MerchantSeckillService;
import com.zeewoncode.pinmall.vo.SeckillActivityVO;
import com.zeewoncode.pinmall.vo.SeckillSkuVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 商家端秒杀活动管理：商家只能管理自己店铺的活动与商品
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MerchantSeckillServiceImpl implements MerchantSeckillService {

    private final SeckillActivityMapper activityMapper;
    private final SeckillSkuMapper seckillSkuMapper;
    private final SkuMapper skuMapper;
    private final SpuMapper spuMapper;
    private final MerchantMapper merchantMapper;
    private final SeckillStockService stockService;

    public List<SeckillActivityVO> listActivities(Long userId) {
        Merchant merchant = currentMerchant(userId);
        List<SeckillActivityVO> result = new ArrayList<>();
        for (SeckillActivity activity : activityMapper.selectByMerchantId(merchant.getId())) {
            List<SeckillSkuVO> skus = seckillSkuMapper
                    .selectDetailByActivityId(activity.getId());
            for (SeckillSkuVO sku : skus) {
                sku.setSoldCount(sku.getTotalStock() - sku.getStock());
            }
            result.add(SeckillActivityVO.builder()
                    .id(activity.getId())
                    .merchantId(merchant.getId())
                    .merchantName(merchant.getShopName())
                    .title(activity.getTitle())
                    .startTime(activity.getStartTime())
                    .endTime(activity.getEndTime())
                    .status(activity.getStatus())
                    .phase(phaseOf(activity))
                    .serverTime(LocalDateTime.now())
                    .skus(skus)
                    .build());
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createActivity(SeckillActivityCreateDTO dto, Long userId) {
        Merchant merchant = currentMerchant(userId);
        if (!dto.getEndTime().isAfter(dto.getStartTime())) {
            throw new BaseException(ErrorCode.SECKILL_ACTIVITY_TIME_ERROR);
        }
        if (dto.getEndTime().isBefore(LocalDateTime.now())) {
            throw new BaseException(ErrorCode.SECKILL_ACTIVITY_TIME_ERROR);
        }

        SeckillActivity activity = SeckillActivity.builder()
                .merchantId(merchant.getId())
                .title(dto.getTitle().trim())
                .startTime(dto.getStartTime())
                .endTime(dto.getEndTime())
                .status(1)
                .build();
        if (activityMapper.insert(activity) != 1) {
            throw new BaseException(ErrorCode.SECKILL_ACTIVITY_CREATE_FAILED);
        }

        List<Long> seckillSkuIds = new ArrayList<>();
        for (SeckillItemCreateDTO item : dto.getItems()) {
            Sku sku = skuMapper.selectById(item.getSkuId());
            validateSku(sku, item.getSeckillPrice());
            Spu spu = loadSpu(sku.getSpuId());
            if (!merchant.getId().equals(spu.getMerchantId())) {
                throw new BaseException(ErrorCode.FORBIDDEN, "只能选择自己店铺的商品");
            }

            SeckillSku seckillSku = SeckillSku.builder()
                    .activityId(activity.getId())
                    .skuId(sku.getId())
                    .seckillPrice(item.getSeckillPrice())
                    .totalStock(item.getStock())
                    .availableStock(item.getStock())
                    .perUserLimit(item.getPerUserLimit() == null
                            ? 1 : item.getPerUserLimit())
                    .build();
            if (seckillSkuMapper.insert(seckillSku) != 1) {
                throw new BaseException(ErrorCode.SECKILL_ACTIVITY_CREATE_FAILED);
            }
            seckillSkuIds.add(seckillSku.getId());
            log.info("商家创建秒杀商品: merchantId={}, activityId={}, skuId={}",
                    merchant.getId(), activity.getId(), sku.getId());
        }

        warmUpAfterCommit(seckillSkuIds);
        return activity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long activityId, Integer status, Long userId) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BaseException(ErrorCode.SECKILL_ACTIVITY_STATUS_ERROR);
        }
        Merchant merchant = currentMerchant(userId);
        SeckillActivity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BaseException(ErrorCode.SECKILL_NOT_EXIST);
        }
        if (!merchant.getId().equals(activity.getMerchantId())) {
            throw new BaseException(ErrorCode.FORBIDDEN, "无权操作其他店铺的秒杀活动");
        }
        if (activityMapper.updateStatus(activityId, status) != 1) {
            throw new BaseException(ErrorCode.SECKILL_ACTIVITY_CREATE_FAILED);
        }
        if (status == 1) {
            List<Long> ids = seckillSkuMapper.selectByActivityId(activityId)
                    .stream().map(SeckillSku::getId).toList();
            warmUpAfterCommit(ids);
        }
    }

    private Merchant currentMerchant(Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) {
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST);
        }
        return merchant;
    }

    private void validateSku(Sku sku, BigDecimal seckillPrice) {
        if (sku == null) {
            throw new BaseException(ErrorCode.SECKILL_SKU_NOT_EXIST);
        }
        if (!Integer.valueOf(1).equals(sku.getStatus())
                || !Integer.valueOf(0).equals(sku.getDeletedFlag())) {
            throw new BaseException(ErrorCode.SKU_IS_NOT_SALE);
        }
        if (seckillPrice.compareTo(sku.getPrice()) >= 0) {
            throw new BaseException(ErrorCode.SECKILL_ACTIVITY_PRICE_ERROR);
        }
    }

    private Spu loadSpu(Long spuId) {
        List<Spu> spus = spuMapper.selectSpuByIds(List.of(spuId));
        if (spus == null || spus.isEmpty()) {
            throw new BaseException(ErrorCode.SPU_NOT_EXIST);
        }
        return spus.get(0);
    }

    private void warmUpAfterCommit(List<Long> seckillSkuIds) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            seckillSkuIds.forEach(stockService::warmUp);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        seckillSkuIds.forEach(stockService::warmUp);
                    }
                });
    }

    private String phaseOf(SeckillActivity activity) {
        if (!Integer.valueOf(1).equals(activity.getStatus())) {
            return "DISABLED";
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(activity.getStartTime())) {
            return "NOT_STARTED";
        }
        if (now.isAfter(activity.getEndTime())) {
            return "ENDED";
        }
        return "ONGOING";
    }
}
