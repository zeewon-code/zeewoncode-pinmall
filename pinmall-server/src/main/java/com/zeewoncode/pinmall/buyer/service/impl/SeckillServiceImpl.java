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
import com.zeewoncode.pinmall.lock.LockExecutor;
import com.zeewoncode.pinmall.lock.LockKeys;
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

/**
 * C 端秒杀服务：活动浏览、秒杀下单与结果查询
 * <p>下单链路：校验活动有效性 → 全局维度限流 → 用户维度限流 → Redis 原子预扣库存/去重 →
 * 发送 MQ 消息（未开启 MQ 时同步落库）；扣减成功后才返回排队中，失败会回滚 Redis 名额</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SeckillServiceImpl implements SeckillService {

    /** 秒杀活动数据访问 */
    private final SeckillActivityMapper activityMapper;
    /** 秒杀 SKU 数据访问 */
    private final SeckillSkuMapper seckillSkuMapper;
    /** 秒杀订单数据访问 */
    private final SeckillOrderMapper seckillOrderMapper;
    /** 秒杀库存服务 */
    private final SeckillStockService stockService;
    /** 秒杀订单服务 */
    private final SeckillOrderService orderService;
    /** 秒杀结果缓存 */
    private final SeckillResultCache resultCache;
    /** 秒杀配置参数 */
    private final SeckillProperties properties;
    /** 秒杀订单消息生产者提供者，未开启 MQ 时为空 */
    private final ObjectProvider<SeckillOrderProducer> producerProvider;
    /** Redisson 客户端，用于分布式限流 */
    private final RedissonClient redissonClient;
    /** 指标注册表，用于上报秒杀监控指标 */
    private final MeterRegistry meterRegistry;
    /** 分布式锁执行器，用于同一 requestId 的串行处理 */
    private final LockExecutor lockExecutor;

    /**
     * 记录秒杀请求次数指标，按结果打标签便于监控各失败原因占比
     *
     * @param result 结果标签：accepted、invalid、rate_limited、already_claimed、sold_out、
     *               business_error、system_error
     */
    private void countSeckill(String result) {
        meterRegistry.counter("pinmall.seckill.requests", "result", result).increment();
    }

    /**
     * 查询秒杀活动列表
     * <p>只返回可见活动（活动启用且店铺未关闭），列表场景不校验启用状态，
     * 由 phase 字段区分未开始/进行中/已结束/已禁用</p>
     *
     * @return 秒杀活动列表
     */
    @Override
    public List<SeckillActivityVO> listActivities() {
        List<SeckillActivityVO> result = new ArrayList<>();
        for (SeckillActivity activity : activityMapper.selectVisible()) {
            result.add(buildActivity(activity, false));
        }
        return result;
    }

    /**
     * 查询秒杀活动详情
     * <p>活动不存在或所属店铺已关闭时抛出 SECKILL_NOT_EXIST；已禁用活动同样不可访问</p>
     *
     * @param activityId 秒杀活动 ID
     * @return 秒杀活动详情，SKU 库存取自 Redis 实时值
     */
    @Override
    public SeckillActivityVO getActivity(Long activityId) {
        SeckillActivity activity = activityMapper.selectVisibleById(activityId);
        if (activity == null) {
            throw new BaseException(ErrorCode.SECKILL_NOT_EXIST, "秒杀活动不存在或店铺已关闭");
        }
        return buildActivity(activity, true);
    }

    /**
     * 秒杀下单
     * <p>幂等处理：同一 requestId 已存在结果（缓存或秒杀订单表）时直接返回原结果，不重复预扣库存；
     * 通过 requestId 维度分布式锁串行处理并发重复请求。新请求依次执行资格校验、
     * 全局与用户维度限流、Redis 原子预扣库存/去重与 MQ 投递（未开启 MQ 时同步落库）；
     * 限流或预扣阶段 Redis 异常时返回秒杀系统繁忙错误码（4106），入库环节异常时回滚预扣名额与结果缓存，
     * 保证库存不被吞掉</p>
     *
     * @param dto    秒杀请求参数，含秒杀 SKU ID 与幂等请求号
     * @param userId 当前用户 ID
     * @return 秒杀结果，已处理过的请求返回原结果，新请求返回排队结果需通过 getResult 轮询
     */
    @Override
    public SeckillResultVO seckill(SeckillRequestDTO dto, Long userId) {
        SeckillResultVO existing = findExistingResult(dto.getRequestId(), userId);
        if (existing != null) {
            return existing;
        }
        return lockExecutor.withLock(
                LockKeys.seckillRequest(dto.getRequestId()), 2000, 10_000,
                () -> doSeckill(dto, userId));
    }

    /**
     * 执行秒杀下单主流程（已持有 requestId 维度锁）
     * <p>锁内二次检查结果，避免同一 requestId 的并发请求重复预扣库存；
     * 资格校验：秒杀 SKU 存在、活动可见且启用、当前时间在活动起止时间内；
     * 先按全局阈值限流，再按同一用户配置间隔限流；Redis 预扣为原子操作，
     * 同一用户重复抢购或库存不足会直接失败；入库环节异常时回滚预扣名额，保证库存不被吞掉</p>
     *
     * @param dto    秒杀请求参数
     * @param userId 当前用户 ID
     * @return 秒杀结果
     */
    private SeckillResultVO doSeckill(SeckillRequestDTO dto, Long userId) {
        SeckillResultVO existing = findExistingResult(dto.getRequestId(), userId);
        if (existing != null) {
            return existing;
        }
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

        boolean rateAcquired;
        try {
            // 第一层：接口全局阈值，防止分布式请求耗尽后端与 MQ 资源
            RRateLimiter globalLimiter = redissonClient.getRateLimiter(SeckillKeys.globalRate());
            globalLimiter.trySetRate(RateType.OVERALL,
                    Math.max(1, properties.getGlobalRateLimit()), 1, RateIntervalUnit.SECONDS);
            if (!globalLimiter.tryAcquire()) {
                rateAcquired = false;
            } else {
                // 第二层：单用户抢购间隔，防止同一用户频繁点击
                RRateLimiter limiter = redissonClient.getRateLimiter(SeckillKeys.rate(userId));
                limiter.trySetRate(RateType.OVERALL, 1,
                        Math.max(1, properties.getRateLimitSeconds()), RateIntervalUnit.SECONDS);
                rateAcquired = limiter.tryAcquire();
            }
        } catch (Exception e) {
            // 限流组件（Redis/Redisson）异常时快速失败，避免向客户端抛出未处理的 500
            countSeckill("system_error");
            log.error("秒杀限流组件异常, requestId={}, userId={}", dto.getRequestId(), userId, e);
            throw new BaseException(ErrorCode.SECKILL_SYSTEM_ERROR);
        }
        if (!rateAcquired) {
            countSeckill("rate_limited");
            throw new BaseException(ErrorCode.OPERATION_TOO_FREQUENT);
        }

        long code;
        try {
            stockService.warmUp(sku.getId());
            code = stockService.tryAcquire(sku.getId(), userId);
        } catch (Exception e) {
            // 预扣结果未知时不主动回滚，避免未扣减时误增库存，由对账任务兜底
            countSeckill("system_error");
            log.error("秒杀库存预扣异常, requestId={}, seckillSkuId={}",
                    dto.getRequestId(), sku.getId(), e);
            throw new BaseException(ErrorCode.SECKILL_SYSTEM_ERROR);
        }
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

        SeckillResultVO queued = SeckillResultVO.builder()
                .requestId(dto.getRequestId())
                .userId(userId)
                .status(SeckillResultVO.QUEUED)
                .build();
        SeckillOrderProducer producer = producerProvider.getIfAvailable();
        boolean async = properties.isMqEnabled() && producer != null;
        try {
            if (async) {
                // 先写入排队结果再投递消息，避免消费端已落库时被后写入的排队结果覆盖，
                // 也保证前端立即轮询结果时能查询到自己的排队记录
                resultCache.save(queued);
                producer.send(message);
            } else {
                orderService.handle(message);
            }
        } catch (SeckillSoldOutException e) {
            if (async) {
                resultCache.delete(dto.getRequestId());
            }
            countSeckill("sold_out");
            stockService.rollback(sku.getId(), userId);
            throw new BaseException(ErrorCode.SECKILL_SOLD_OUT);
        } catch (BaseException e) {
            if (async) {
                resultCache.delete(dto.getRequestId());
            }
            countSeckill("business_error");
            stockService.rollback(sku.getId(), userId);
            throw e;
        } catch (Exception e) {
            if (async) {
                resultCache.delete(dto.getRequestId());
            }
            countSeckill("system_error");
            log.error("秒杀下单失败, requestId={}", dto.getRequestId(), e);
            stockService.rollback(sku.getId(), userId);
            throw new BaseException(ErrorCode.SECKILL_SYSTEM_ERROR);
        }

        countSeckill("accepted");
        return queued;
    }

    /**
     * 查询秒杀下单结果
     * <p>优先读缓存，未命中则查秒杀订单表并回写缓存；秒杀订单状态 1=成功、2=失败、
     * 其它按排队中返回；只允许查询自己的请求，越权返回 FORBIDDEN</p>
     *
     * @param requestId 秒杀请求号
     * @param userId    当前用户 ID
     * @return 秒杀结果
     */
    @Override
    public SeckillResultVO getResult(String requestId, Long userId) {
        SeckillResultVO result = findExistingResult(requestId, userId);
        if (result == null) {
            throw new BaseException(ErrorCode.SECKILL_RESULT_NOT_FOUND);
        }
        return result;
    }

    /**
     * 按 requestId 查询已有秒杀结果：优先读缓存，未命中则查秒杀订单表并回写缓存。
     * 结果归属其他用户时抛出 FORBIDDEN；不存在时返回 null
     *
     * @param requestId 秒杀请求号
     * @param userId    当前用户 ID
     * @return 已有秒杀结果，不存在时返回 null
     */
    private SeckillResultVO findExistingResult(String requestId, Long userId) {
        SeckillResultVO cached = resultCache.get(requestId);
        if (cached != null) {
            checkOwner(cached, userId);
            return cached;
        }
        SeckillOrder record = seckillOrderMapper.selectByRequestId(requestId);
        if (record == null) {
            return null;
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

    /**
     * 校验秒杀结果归属，防止越权查看他人秒杀结果
     *
     * @param result 缓存中的秒杀结果
     * @param userId 当前用户 ID
     */
    private void checkOwner(SeckillResultVO result, Long userId) {
        if (result.getUserId() != null && !result.getUserId().equals(userId)) {
            throw new BaseException(ErrorCode.FORBIDDEN);
        }
    }

    /**
     * 校验活动是否可参与秒杀
     * <p>依次校验：活动非空 → 状态为启用 → 未早于开始时间 → 未晚于结束时间，
     * 任一不满足抛出对应业务异常</p>
     *
     * @param activity 秒杀活动
     */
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

    /**
     * 组装秒杀活动 VO
     * <p>库存与已售数量取自 Redis 实时值（而非数据库），保证前端展示与抢购名额一致；
     * checkStatus=true 时（详情场景）额外校验活动必须为启用状态</p>
     *
     * @param activity    秒杀活动
     * @param checkStatus 是否校验活动启用状态
     * @return 秒杀活动 VO
     */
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

    /**
     * 计算活动所处阶段
     * <p>状态非启用时为 DISABLED；启用状态下按服务器时间与起止时间比较，
     * 依次返回 NOT_STARTED / ENDED / ONGOING</p>
     *
     * @param activity 秒杀活动
     * @return 阶段标识：DISABLED、NOT_STARTED、ONGOING、ENDED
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
