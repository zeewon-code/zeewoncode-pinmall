package com.zeewoncode.pinmall.buyer.service.impl;

import com.zeewoncode.pinmall.buyer.service.SeckillService;
import com.zeewoncode.pinmall.cache.SeckillKeys;
import com.zeewoncode.pinmall.cache.SeckillResultCache;
import com.zeewoncode.pinmall.cache.SeckillStockService;
import com.zeewoncode.pinmall.config.SeckillProperties;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.dto.SeckillOrderMessage;
import com.zeewoncode.pinmall.dto.SeckillRequestDTO;
import com.zeewoncode.pinmall.entity.SeckillActivity;
import com.zeewoncode.pinmall.entity.SeckillOrder;
import com.zeewoncode.pinmall.entity.SeckillSku;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.exception.SeckillSoldOutException;
import com.zeewoncode.pinmall.mapper.SeckillActivityMapper;
import com.zeewoncode.pinmall.mapper.SeckillOrderMapper;
import com.zeewoncode.pinmall.mapper.SeckillSkuMapper;
import com.zeewoncode.pinmall.mq.SeckillOrderProducer;
import com.zeewoncode.pinmall.support.SeckillOrderService;
import com.zeewoncode.pinmall.vo.SeckillActivityVO;
import com.zeewoncode.pinmall.vo.SeckillResultVO;
import com.zeewoncode.pinmall.vo.SeckillSkuVO;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RRateLimiter;
import org.redisson.api.RateIntervalUnit;
import org.redisson.api.RateType;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SeckillServiceImpl implements SeckillService {

    private final SeckillActivityMapper activityMapper;
    private final SeckillSkuMapper seckillSkuMapper;
    private final SeckillOrderMapper seckillOrderMapper;
    private final SeckillStockService stockService;
    private final SeckillOrderService orderService;
    private final SeckillResultCache resultCache;
    private final SeckillProperties properties;
    private final ObjectProvider<SeckillOrderProducer> producerProvider;
    private final RedissonClient redissonClient;
    private final MeterRegistry meterRegistry;

    private void countSeckill(String result) {
        meterRegistry.counter("pinmall.seckill.requests", "result", result).increment();
    }

    @Override
    public List<SeckillActivityVO> listActivities() {
        List<SeckillActivityVO> result = new ArrayList<>();
        for (SeckillActivity activity : activityMapper.selectVisible()) {
            result.add(buildActivity(activity, false));
        }
        return result;
    }

    @Override
    public SeckillActivityVO getActivity(Long activityId) {
        SeckillActivity activity = activityMapper.selectVisibleById(activityId);
        if (activity == null) {
            throw new BaseException(ErrorCode.SECKILL_NOT_EXIST, "秒杀活动不存在或店铺已关闭");
        }
        return buildActivity(activity, true);
    }

    @Override
    public SeckillResultVO seckill(SeckillRequestDTO dto, Long userId) {
        SeckillSku sku = seckillSkuMapper.selectById(dto.getSeckillSkuId());
        if (sku == null) {
            countSeckill("invalid");
            throw new BaseException(ErrorCode.SECKILL_SKU_NOT_EXIST);
        }
        SeckillActivity activity = activityMapper.selectVisibleById(sku.getActivityId());
        if (activity == null) {
            countSeckill("invalid");
            throw new BaseException(ErrorCode.SECKILL_NOT_EXIST, "秒杀活动不存在或店铺已关闭");
        }
        validateActivity(activity);

        RRateLimiter limiter = redissonClient.getRateLimiter(SeckillKeys.rate(userId));
        limiter.trySetRate(RateType.OVERALL, 1,
                Math.max(1, properties.getRateLimitSeconds()), RateIntervalUnit.SECONDS);
        if (!limiter.tryAcquire()) {
            countSeckill("rate_limited");
            throw new BaseException(ErrorCode.OPERATION_TOO_FREQUENT);
        }

        stockService.warmUp(sku.getId());
        long code = stockService.tryAcquire(sku.getId(), userId);
        if (code == -2) {
            countSeckill("already_claimed");
            throw new BaseException(ErrorCode.SECKILL_ALREADY_CLAIMED);
        }
        if (code == -1) {
            countSeckill("sold_out");
            throw new BaseException(ErrorCode.SECKILL_SOLD_OUT);
        }

        SeckillOrderMessage message = SeckillOrderMessage.builder()
                .requestId(dto.getRequestId())
                .userId(userId)
                .activityId(sku.getActivityId())
                .seckillSkuId(sku.getId())
                .timestamp(System.currentTimeMillis())
                .build();

        try {
            SeckillOrderProducer producer = producerProvider.getIfAvailable();
            if (properties.isMqEnabled() && producer != null) {
                producer.send(message);
            } else {
                orderService.handle(message);
            }
        } catch (SeckillSoldOutException e) {
            countSeckill("sold_out");
            stockService.rollback(sku.getId(), userId);
            throw new BaseException(ErrorCode.SECKILL_SOLD_OUT);
        } catch (BaseException e) {
            countSeckill("business_error");
            stockService.rollback(sku.getId(), userId);
            throw e;
        } catch (Exception e) {
            countSeckill("system_error");
            log.error("秒杀下单失败, requestId={}", dto.getRequestId(), e);
            stockService.rollback(sku.getId(), userId);
            throw new BaseException(ErrorCode.SECKILL_SYSTEM_ERROR);
        }

        countSeckill("accepted");
        return SeckillResultVO.queued(dto.getRequestId());
    }

    @Override
    public SeckillResultVO getResult(String requestId, Long userId) {
        SeckillResultVO cached = resultCache.get(requestId);
        if (cached != null) {
            checkOwner(cached, userId);
            return cached;
        }
        SeckillOrder record = seckillOrderMapper.selectByRequestId(requestId);
        if (record == null) {
            throw new BaseException(ErrorCode.SECKILL_RESULT_NOT_FOUND);
        }
        if (!userId.equals(record.getUserId())) {
            throw new BaseException(ErrorCode.FORBIDDEN);
        }
        SeckillResultVO result = SeckillResultVO.builder()
                .requestId(requestId)
                .userId(record.getUserId())
                .status(switch (record.getStatus()) {
                    case 1 -> SeckillResultVO.SUCCESS;
                    case 2 -> SeckillResultVO.FAILED;
                    default -> SeckillResultVO.QUEUED;
                })
                .orderId(record.getOrderId())
                .failReason(record.getFailReason())
                .build();
        resultCache.save(result);
        return result;
    }

    private void checkOwner(SeckillResultVO result, Long userId) {
        if (result.getUserId() != null && !result.getUserId().equals(userId)) {
            throw new BaseException(ErrorCode.FORBIDDEN);
        }
    }

    private void validateActivity(SeckillActivity activity) {
        if (activity == null) {
            throw new BaseException(ErrorCode.SECKILL_NOT_EXIST);
        }
        if (!Integer.valueOf(1).equals(activity.getStatus())) {
            throw new BaseException(ErrorCode.SECKILL_ACTIVITY_DISABLED);
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(activity.getStartTime())) {
            throw new BaseException(ErrorCode.SECKILL_NOT_STARTED);
        }
        if (now.isAfter(activity.getEndTime())) {
            throw new BaseException(ErrorCode.SECKILL_ENDED);
        }
    }

    private SeckillActivityVO buildActivity(SeckillActivity activity, boolean checkStatus) {
        if (checkStatus && !Integer.valueOf(1).equals(activity.getStatus())) {
            throw new BaseException(ErrorCode.SECKILL_ACTIVITY_DISABLED);
        }
        List<SeckillSkuVO> skus = seckillSkuMapper
                .selectDetailByActivityId(activity.getId());
        for (SeckillSkuVO sku : skus) {
            int stock = stockService.getStock(sku.getSeckillSkuId());
            sku.setStock(stock);
            sku.setSoldCount(sku.getTotalStock() - stock);
        }
        return SeckillActivityVO.builder()
                .id(activity.getId())
                .title(activity.getTitle())
                .startTime(activity.getStartTime())
                .endTime(activity.getEndTime())
                .status(activity.getStatus())
                .phase(phaseOf(activity))
                .serverTime(LocalDateTime.now())
                .skus(skus)
                .build();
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
