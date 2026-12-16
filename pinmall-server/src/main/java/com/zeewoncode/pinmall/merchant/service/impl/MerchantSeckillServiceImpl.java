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

    /** 秒杀活动数据访问 */
    private final SeckillActivityMapper activityMapper;
    /** 秒杀商品数据访问 */
    private final SeckillSkuMapper seckillSkuMapper;
    /** 商品规格数据访问 */
    private final SkuMapper skuMapper;
    /** 商品数据访问 */
    private final SpuMapper spuMapper;
    /** 店铺数据访问 */
    private final MerchantMapper merchantMapper;
    /** 秒杀库存缓存服务 */
    private final SeckillStockService stockService;

    /**
     * 查询商家自己的秒杀活动列表。
     * 秒杀商品的已售数量由「总库存 - 剩余库存」推算，并额外返回活动阶段与服务端当前时间。
     *
     * @param userId 当前登录用户 ID，用于反查所属商家
     * @return 秒杀活动视图列表
     */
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

    /**
     * 创建秒杀活动及其秒杀商品。
     * 校验活动时间（结束时间须晚于开始时间且不早于当前时间），活动创建后初始状态为启用（1）；
     * 秒杀商品由 {@link #createItems} 校验并写入，过程中会把秒杀数量从普通 SKU 库存中划走，
     * 事务提交后再预热秒杀库存缓存。
     *
     * @param dto    活动创建参数
     * @param userId 当前登录用户 ID
     * @return 新创建活动的 ID
     */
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

    /**
     * 编辑尚未开始的秒杀活动。
     * 仅活动所属商家可操作，且活动开始后禁止编辑；时间规则与创建一致。
     * 处理顺序为：先归还原活动预留在普通 SKU 上的库存，再删除旧秒杀商品、按新参数重建，
     * 最后在事务提交后淘汰旧秒杀商品缓存并预热新缓存，避免缓存与库不一致。
     *
     * @param activityId 活动 ID
     * @param dto        活动编辑参数
     * @param userId     当前登录用户 ID
     */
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

    /**
     * 启用/停用秒杀活动。
     * 状态只接受 0（停用）与 1（启用）；启用时若活动尚未结束，会把剩余秒杀库存再次从普通 SKU 划走，
     * 停用时则把未售出的秒杀库存归还给普通 SKU，最后统一处理库存缓存。
     *
     * @param activityId 活动 ID
     * @param status     目标状态，0 停用 / 1 启用
     * @param userId     当前登录用户 ID
     */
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

    /**
     * 删除秒杀活动（逻辑删除）。
     * 只有已停用（status=0）的活动可以删除；删除前兜底归还仍预留的普通 SKU 库存，
     * 秒杀商品记录本身保留（历史订单退款仍需回补库存），提交后清理对应库存缓存。
     *
     * @param activityId 活动 ID
     * @param userId     当前登录用户 ID
     */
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

    /**
     * 按登录用户查当前商家，不存在时抛出商家不存在异常。
     * 用于所有商家端操作的身份与店铺归属校验。
     *
     * @param userId 当前登录用户 ID
     * @return 对应的商家信息
     */
    private Merchant currentMerchant(Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) {
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST);
        }
        return merchant;
    }

    /**
     * 校验秒杀商品参数：存在性、上架与未删除、秒杀价必须低于原价、秒杀库存不得超过可售库存。
     * 可售库存按「库存 - 锁定库存」计算，因为秒杀下单时仍会扣减普通 SKU 库存。
     *
     * @param sku          普通 SKU
     * @param seckillPrice 秒杀价
     * @param seckillStock 秒杀库存
     */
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

    /**
     * 加载 SPU，不存在时抛出异常；用于校验秒杀商品是否属于当前商家。
     *
     * @param spuId SPU ID
     * @return SPU 实体
     */
    private Spu loadSpu(Long spuId) {
        List<Spu> spus = spuMapper.selectSpuByIds(List.of(spuId));
        if (spus == null || spus.isEmpty()) {
            throw new BaseException(ErrorCode.SPU_NOT_EXIST);
        }
        return spus.get(0);
    }

    /**
     * 事务提交后预热秒杀库存缓存（写库成功后才会写缓存，避免脏缓存）。
     *
     * @param seckillSkuIds 秒杀商品 ID 列表
     */
    private void warmUpAfterCommit(List<Long> seckillSkuIds) {
        runAfterCommit(() -> seckillSkuIds.forEach(stockService::warmUp));
    }

    /**
     * 事务提交后执行指定动作；当前无事务上下文时立即执行。
     * 用于保证缓存刷新等副作用只发生在数据库写入真正提交之后。
     *
     * @param action 待执行动作
     */
    private void runAfterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    /**
                     * 事务提交成功后的回调，执行前面注册的动作。
                     */
                    @Override
                    public void afterCommit() {
                        action.run();
                    }
                });
    }

    /**
     * 计算活动展示阶段：停用优先返回 DISABLED，其余按时间判定未开始/进行中/已结束。
     *
     * @param activity 秒杀活动
     * @return 阶段标识：DISABLED / NOT_STARTED / ONGOING / ENDED
     */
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
