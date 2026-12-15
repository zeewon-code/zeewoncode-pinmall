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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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

        List<Long> seckillSkuIds = createItems(
                activity.getId(), dto.getItems(), merchant.getId());
        warmUpAfterCommit(seckillSkuIds);
        return activity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateActivity(Long activityId, SeckillActivityCreateDTO dto, Long userId) {
        Merchant merchant = currentMerchant(userId);
        SeckillActivity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BaseException(ErrorCode.SECKILL_NOT_EXIST);
        }
        if (!merchant.getId().equals(activity.getMerchantId())) {
            throw new BaseException(ErrorCode.FORBIDDEN, "无权操作其他店铺的秒杀活动");
        }
        LocalDateTime now = LocalDateTime.now();
        if (!activity.getStartTime().isAfter(now)) {
            throw new BaseException(ErrorCode.SECKILL_ACTIVITY_STATUS_ERROR, "活动已开始，不能编辑");
        }
        if (!dto.getEndTime().isAfter(dto.getStartTime())) {
            throw new BaseException(ErrorCode.SECKILL_ACTIVITY_TIME_ERROR);
        }
        if (dto.getEndTime().isBefore(now)) {
            throw new BaseException(ErrorCode.SECKILL_ACTIVITY_TIME_ERROR);
        }

        // 活动开始前不存在秒杀订单，可安全重建秒杀商品
        List<Long> oldSeckillSkuIds = seckillSkuMapper.selectByActivityId(activityId)
                .stream().map(SeckillSku::getId).toList();

        SeckillActivity updated = SeckillActivity.builder()
                .id(activityId)
                .merchantId(merchant.getId())
                .title(dto.getTitle().trim())
                .startTime(dto.getStartTime())
                .endTime(dto.getEndTime())
                .build();
        if (activityMapper.update(updated) != 1) {
            throw new BaseException(ErrorCode.SECKILL_ACTIVITY_CREATE_FAILED);
        }
        // 编辑前先归还原活动占用的普通 SKU 库存，避免重复划扣
        releaseReservedStock(activityId);
        seckillSkuMapper.deleteByActivityId(activityId);
        List<Long> newSeckillSkuIds = createItems(
                activityId, dto.getItems(), merchant.getId());

        runAfterCommit(() -> {
            oldSeckillSkuIds.forEach(stockService::evict);
            newSeckillSkuIds.forEach(stockService::warmUp);
        });
        log.info("商家编辑秒杀活动: merchantId={}, activityId={}, skuCount={}",
                merchant.getId(), activityId, newSeckillSkuIds.size());
    }

    /**
     * 校验并写入活动下的秒杀商品，创建与编辑共用
     */
    private List<Long> createItems(Long activityId, List<SeckillItemCreateDTO> items,
                                   Long merchantId) {
        List<Long> seckillSkuIds = new ArrayList<>();
        Set<Long> skuIds = new HashSet<>();
        for (SeckillItemCreateDTO item : items) {
            if (!skuIds.add(item.getSkuId())) {
                throw new BaseException(ErrorCode.PARAM_ERROR, "存在重复的秒杀商品");
            }
            Sku sku = skuMapper.selectById(item.getSkuId());
            validateSku(sku, item.getSeckillPrice(), item.getStock());
            Spu spu = loadSpu(sku.getSpuId());
            if (!merchantId.equals(spu.getMerchantId())) {
                throw new BaseException(ErrorCode.FORBIDDEN, "只能选择自己店铺的商品");
            }

            // 从普通 SKU 库存中划走秒杀数量，使两套库存相互独立；条件更新保证不会扣成负数
            if (skuMapper.reserveStockForSeckill(sku.getId(), item.getStock()) != 1) {
                throw new BaseException(ErrorCode.SECKILL_STOCK_EXCEED,
                        "秒杀库存不能超过该商品可售库存");
            }

            SeckillSku seckillSku = SeckillSku.builder()
                    .activityId(activityId)
                    .skuId(sku.getId())
                    .seckillPrice(item.getSeckillPrice())
                    .totalStock(item.getStock())
                    .availableStock(item.getStock())
                    .perUserLimit(item.getPerUserLimit() == null
                            ? 1 : item.getPerUserLimit())
                    .reservedFlag(1)
                    .build();
            if (seckillSkuMapper.insert(seckillSku) != 1) {
                throw new BaseException(ErrorCode.SECKILL_ACTIVITY_CREATE_FAILED);
            }
            seckillSkuIds.add(seckillSku.getId());
            log.info("商家保存秒杀商品: merchantId={}, activityId={}, skuId={}",
                    merchantId, activityId, sku.getId());
        }
        return seckillSkuIds;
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
            // 重新启用时把剩余秒杀库存再次从普通 SKU 划走
            if (activity.getEndTime().isAfter(LocalDateTime.now())) {
                reserveForActivity(activityId);
            }
            List<Long> ids = seckillSkuMapper.selectByActivityId(activityId)
                    .stream().map(SeckillSku::getId).toList();
            warmUpAfterCommit(ids);
        } else {
            // 停用时把未售出的秒杀库存归还给普通 SKU
            releaseReservedStock(activityId);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteActivity(Long activityId, Long userId) {
        Merchant merchant = currentMerchant(userId);
        SeckillActivity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BaseException(ErrorCode.SECKILL_NOT_EXIST);
        }
        if (!merchant.getId().equals(activity.getMerchantId())) {
            throw new BaseException(ErrorCode.FORBIDDEN, "无权操作其他店铺的秒杀活动");
        }
        if (!Integer.valueOf(0).equals(activity.getStatus())) {
            throw new BaseException(ErrorCode.SECKILL_ACTIVITY_STATUS_ERROR, "仅已停用的活动可以删除");
        }

        List<SeckillSku> seckillSkus = seckillSkuMapper.selectByActivityId(activityId);
        // 停用时已归还库存，这里兜底处理仍有预留的情况
        releaseReservedStock(activityId);
        // 逻辑删除：秒杀商品保留，历史订单退款时仍需回补对应普通 SKU 库存
        if (activityMapper.markDeleted(activityId) != 1) {
            throw new BaseException(ErrorCode.SECKILL_ACTIVITY_CREATE_FAILED);
        }
        runAfterCommit(() -> seckillSkus.forEach(s -> stockService.evict(s.getId())));
        log.info("商家删除秒杀活动: merchantId={}, activityId={}", merchant.getId(), activityId);
    }

    /**
     * 归还活动占用的普通 SKU 库存（只归还尚未售出的部分）
     */
    private void releaseReservedStock(Long activityId) {
        for (SeckillSku seckillSku : seckillSkuMapper.selectReservedByActivityId(activityId)) {
            Integer remaining = seckillSku.getAvailableStock();
            if (remaining != null && remaining > 0) {
                skuMapper.restoreStock(seckillSku.getSkuId(), remaining);
            }
            seckillSkuMapper.clearReserved(seckillSku.getId());
            stockService.evict(seckillSku.getId());
            log.info("归还秒杀预留库存: activityId={}, seckillSkuId={}, quantity={}",
                    activityId, seckillSku.getId(), remaining);
        }
    }

    /**
     * 重新占用活动的剩余库存（停用后再次启用）
     */
    private void reserveForActivity(Long activityId) {
        for (SeckillSku seckillSku : seckillSkuMapper.selectUnreservedByActivityId(activityId)) {
            Integer remaining = seckillSku.getAvailableStock();
            if (remaining == null || remaining <= 0) {
                seckillSkuMapper.markReserved(seckillSku.getId());
                continue;
            }
            if (skuMapper.reserveStockForSeckill(seckillSku.getSkuId(), remaining) != 1) {
                throw new BaseException(ErrorCode.SECKILL_STOCK_EXCEED,
                        "商品可售库存不足，无法重新启用该活动");
            }
            seckillSkuMapper.markReserved(seckillSku.getId());
        }
    }

    private Merchant currentMerchant(Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) {
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST);
        }
        return merchant;
    }

    private void validateSku(Sku sku, BigDecimal seckillPrice, Integer seckillStock) {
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
        // 秒杀下单会同时扣减普通 SKU 库存，秒杀库存超过可售库存会导致抢到后下单失败
        int locked = sku.getLockedStock() == null ? 0 : sku.getLockedStock();
        int available = sku.getStock() - locked;
        if (seckillStock > available) {
            throw new BaseException(ErrorCode.SECKILL_STOCK_EXCEED,
                    "秒杀库存不能超过该商品可售库存（当前可售 " + available + "）");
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
        runAfterCommit(() -> seckillSkuIds.forEach(stockService::warmUp));
    }

    private void runAfterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        action.run();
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
