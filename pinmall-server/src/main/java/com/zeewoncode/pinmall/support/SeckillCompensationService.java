package com.zeewoncode.pinmall.support;

import com.zeewoncode.pinmall.cache.SeckillResultCache;
import com.zeewoncode.pinmall.cache.SeckillStockService;
import com.zeewoncode.pinmall.dto.SeckillOrderMessage;
import com.zeewoncode.pinmall.entity.SeckillOrder;
import com.zeewoncode.pinmall.mapper.SeckillOrderMapper;
import com.zeewoncode.pinmall.vo.SeckillResultVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 秒杀补偿：失败标记、结果缓存、Redis 回滚
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SeckillCompensationService {

    /** 秒杀订单数据访问 */
    private final SeckillOrderMapper seckillOrderMapper;
    /** 秒杀结果缓存 */
    private final SeckillResultCache resultCache;
    /** 秒杀库存缓存服务 */
    private final SeckillStockService stockService;

    /**
     * 把秒杀请求标记为失败，并写入失败结果缓存供前端轮询。
     * 已成功的请求不会被改写；只有确实产生失败记录时才在事务提交后回滚 Redis 库存与购买资格，
     * 使用独立事务保证调用方异常回滚时补偿依然生效。
     *
     * @param message 秒杀请求消息
     * @param reason  失败原因
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(SeckillOrderMessage message, String reason) {
        SeckillOrder existing = seckillOrderMapper
                .selectByRequestId(message.getRequestId());

        boolean shouldRollback = false;
        if (existing != null && Integer.valueOf(1).equals(existing.getStatus())) {
            resultCache.save(success(message, existing.getOrderId()));
            return;
        }
        if (existing == null) {
            SeckillOrder failed = SeckillOrder.builder()
                    .requestId(message.getRequestId())
                    .userId(message.getUserId())
                    .activityId(message.getActivityId())
                    .seckillSkuId(message.getSeckillSkuId())
                    .status(2)
                    .failReason(reason)
                    .build();
            try {
                seckillOrderMapper.insertFailed(failed);
                shouldRollback = true;
            } catch (DuplicateKeyException e) {
                log.warn("秒杀失败记录已存在, requestId={}", message.getRequestId());
            }
        } else if (Integer.valueOf(0).equals(existing.getStatus())) {
            shouldRollback = seckillOrderMapper.markFailed(
                    message.getRequestId(), reason) == 1;
        }

        resultCache.save(failed(message, reason));
        if (shouldRollback) {
            stockService.rollbackAfterCommit(
                    message.getSeckillSkuId(), message.getUserId());
        }
    }

    /**
     * 把秒杀请求标记为成功并回写真实订单号，同时更新成功结果缓存。
     * 使用独立事务，避免与调用方事务一起回滚导致状态不一致。
     *
     * @param message 秒杀请求消息
     * @param orderId 创建成功的订单 ID
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markSuccess(SeckillOrderMessage message, Long orderId) {
        seckillOrderMapper.markSuccess(message.getRequestId(), orderId);
        resultCache.save(success(message, orderId));
    }

    /**
     * 构造秒杀成功的结果视图，供前端轮询读取。
     *
     * @param message 秒杀请求消息
     * @param orderId 已创建的订单 ID
     * @return 成功结果视图
     */
    private SeckillResultVO success(SeckillOrderMessage message, Long orderId) {
        return SeckillResultVO.builder()
                .requestId(message.getRequestId())
                .userId(message.getUserId())
                .status(SeckillResultVO.SUCCESS)
                .orderId(orderId)
                .build();
    }

    /**
     * 构造秒杀失败的结果视图，供前端轮询读取。
     *
     * @param message 秒杀请求消息
     * @param reason  失败原因
     * @return 失败结果视图
     */
    private SeckillResultVO failed(SeckillOrderMessage message, String reason) {
        return SeckillResultVO.builder()
                .requestId(message.getRequestId())
                .userId(message.getUserId())
                .status(SeckillResultVO.FAILED)
                .failReason(reason)
                .build();
    }
}
