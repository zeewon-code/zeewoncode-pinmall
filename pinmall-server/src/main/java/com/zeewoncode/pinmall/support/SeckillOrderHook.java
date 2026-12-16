package com.zeewoncode.pinmall.support;

import com.zeewoncode.pinmall.cache.SeckillResultCache;
import com.zeewoncode.pinmall.cache.SeckillStockService;
import com.zeewoncode.pinmall.entity.SeckillActivity;
import com.zeewoncode.pinmall.entity.SeckillOrder;
import com.zeewoncode.pinmall.entity.SeckillSku;
import com.zeewoncode.pinmall.mapper.SeckillActivityMapper;
import com.zeewoncode.pinmall.mapper.SeckillOrderMapper;
import com.zeewoncode.pinmall.mapper.SeckillSkuMapper;
import com.zeewoncode.pinmall.mapper.SkuMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 秒杀订单取消/退款后的库存回补钩子
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SeckillOrderHook {

    /** 秒杀订单数据访问 */
    private final SeckillOrderMapper seckillOrderMapper;
    /** 秒杀商品数据访问 */
    private final SeckillSkuMapper seckillSkuMapper;
    /** 秒杀活动数据访问 */
    private final SeckillActivityMapper activityMapper;
    /** 商品 SKU 数据访问 */
    private final SkuMapper skuMapper;
    /** 秒杀库存缓存服务 */
    private final SeckillStockService stockService;
    /** 秒杀结果缓存 */
    private final SeckillResultCache resultCache;

    /**
     * 判断订单是否为秒杀订单。
     * 秒杀库存在活动创建时已从普通 SKU 划走，取消/退款时不能再回补普通库存。
     */
    public boolean isSeckillOrder(Long orderId) {
        return seckillOrderMapper.selectByOrderId(orderId) != null;
    }

    /**
     * 普通取消/超时关闭/退款后调用：
     * 如果是秒杀订单，回补 seckill_sku 库存、Redis 库存，并释放用户购买资格
     */
    public void restoreIfSeckill(Long orderId) {
        SeckillOrder record = seckillOrderMapper.selectByOrderId(orderId);
        if (record == null || !Integer.valueOf(1).equals(record.getStatus())) {
            return;
        }
        // 先原子地把成功记录关闭，避免取消和退款并发时重复回补
        if (seckillOrderMapper.markClosedByOrderId(orderId, "订单取消或退款") != 1) {
            return;
        }

        SeckillSku seckillSku = seckillSkuMapper.selectById(record.getSeckillSkuId());
        SeckillActivity activity = seckillSku == null
                ? null : activityMapper.selectById(seckillSku.getActivityId());
        boolean active = activity != null
                && Integer.valueOf(1).equals(activity.getStatus())
                && !Integer.valueOf(1).equals(activity.getDeletedFlag())
                && activity.getEndTime() != null
                && activity.getEndTime().isAfter(LocalDateTime.now());

        // 活动仍在进行且启用时回补秒杀池；活动已结束、停用或已删除时秒杀池不再售卖，
        // 回补应直接还给普通 SKU
        if (!active) {
            if (seckillSku != null) {
                skuMapper.restoreStock(seckillSku.getSkuId(), 1);
            }
            // 活动已结束，清掉秒杀缓存以免重新预热出无效库存
            stockService.evict(record.getSeckillSkuId());
            resultCache.delete(record.getRequestId());
            log.info("秒杀库存已归还普通SKU, orderId={}, skuId={}",
                    orderId, seckillSku == null ? null : seckillSku.getSkuId());
            return;
        }

        if (seckillSkuMapper.restoreStock(record.getSeckillSkuId()) != 1) {
            log.warn("秒杀库存回补失败, orderId={}, seckillSkuId={}",
                    orderId, record.getSeckillSkuId());
            return;
        }
        stockService.restoreAfterCommit(record.getSeckillSkuId(), record.getUserId());
        resultCache.delete(record.getRequestId());
        log.info("秒杀库存已回补并释放购买资格, orderId={}, seckillSkuId={}, userId={}",
                orderId, record.getSeckillSkuId(), record.getUserId());
    }
}
