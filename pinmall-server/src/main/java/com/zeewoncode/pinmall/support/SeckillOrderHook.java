package com.zeewoncode.pinmall.support;

import com.zeewoncode.pinmall.cache.SeckillStockService;
import com.zeewoncode.pinmall.entity.SeckillOrder;
import com.zeewoncode.pinmall.mapper.SeckillOrderMapper;
import com.zeewoncode.pinmall.mapper.SeckillSkuMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 秒杀订单取消/超时后的库存回补钩子
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SeckillOrderHook {

    private final SeckillOrderMapper seckillOrderMapper;
    private final SeckillSkuMapper seckillSkuMapper;
    private final SeckillStockService stockService;

    /**
     * 普通取消/超时关闭订单后调用：
     * 如果是秒杀订单，回补 seckill_sku 库存和 Redis 库存
     */
    public void restoreIfSeckill(Long orderId) {
        SeckillOrder record = seckillOrderMapper.selectByOrderId(orderId);
        if (record == null) {
            return;
        }
        int restored = seckillSkuMapper.restoreStock(record.getSeckillSkuId());
        if (restored == 1) {
            stockService.incrementAfterCommit(record.getSeckillSkuId());
            log.info("秒杀库存已回补, orderId={}, seckillSkuId={}",
                    orderId, record.getSeckillSkuId());
        }
    }
}
