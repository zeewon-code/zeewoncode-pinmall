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

    private final SeckillOrderMapper seckillOrderMapper;
    private final SeckillResultCache resultCache;
    private final SeckillStockService stockService;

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

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markSuccess(SeckillOrderMessage message, Long orderId) {
        seckillOrderMapper.markSuccess(message.getRequestId(), orderId);
        resultCache.save(success(message, orderId));
    }

    private SeckillResultVO success(SeckillOrderMessage message, Long orderId) {
        return SeckillResultVO.builder()
                .requestId(message.getRequestId())
                .userId(message.getUserId())
                .status(SeckillResultVO.SUCCESS)
                .orderId(orderId)
                .build();
    }

    private SeckillResultVO failed(SeckillOrderMessage message, String reason) {
        return SeckillResultVO.builder()
                .requestId(message.getRequestId())
                .userId(message.getUserId())
                .status(SeckillResultVO.FAILED)
                .failReason(reason)
                .build();
    }
}
