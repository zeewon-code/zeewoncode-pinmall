package com.zeewoncode.pinmall.support;

import com.zeewoncode.pinmall.cache.SeckillResultCache;
import com.zeewoncode.pinmall.cache.SeckillStockService;
import com.zeewoncode.pinmall.entity.SeckillOrder;
import com.zeewoncode.pinmall.mapper.SeckillOrderMapper;
import com.zeewoncode.pinmall.mapper.SeckillSkuMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 秒杀订单取消/退款后的库存回补钩子
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SeckillOrderHook {

    private final SeckillOrderMapper seckillOrderMapper;
    private final SeckillSkuMapper seckillSkuMapper;
    private final SeckillStockService stockService;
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
