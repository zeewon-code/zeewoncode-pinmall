package com.zeewoncode.pinmall.admin.service.impl;

import com.zeewoncode.pinmall.admin.service.SeckillDashboardService;
import com.zeewoncode.pinmall.entity.Merchant;
import com.zeewoncode.pinmall.entity.SeckillActivity;
import com.zeewoncode.pinmall.mapper.MerchantMapper;
import com.zeewoncode.pinmall.mapper.SeckillActivityMapper;
import com.zeewoncode.pinmall.mapper.SeckillOrderMapper;
import com.zeewoncode.pinmall.mapper.SeckillSkuMapper;
import com.zeewoncode.pinmall.vo.SeckillActivityVO;
import com.zeewoncode.pinmall.vo.SeckillDashboardVO;
import com.zeewoncode.pinmall.vo.SeckillSkuVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 管理端秒杀数据看板：只读，不提供活动编辑能力
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SeckillDashboardServiceImpl implements SeckillDashboardService {

    /** 秒杀活动数据访问 */
    private final SeckillActivityMapper activityMapper;
    /** 秒杀商品数据访问 */
    private final SeckillSkuMapper seckillSkuMapper;
    /** 秒杀订单数据访问 */
    private final SeckillOrderMapper seckillOrderMapper;
    /** 商家数据访问 */
    private final MerchantMapper merchantMapper;

    /**
     * 统计秒杀看板数据
     * <p>遍历全部活动（含已禁用/已结束），按活动汇总 SKU 数、总库存、已售数量、
     * 成交单数与成交金额，并聚合进行中活动数与参与商家数</p>
     *
     * @return 秒杀看板数据
     */
    public SeckillDashboardVO dashboard() {
        List<SeckillActivity> activities = activityMapper.selectAll();
        List<SeckillActivityVO> activityVOs = new ArrayList<>();

        Set<Long> merchantIds = new HashSet<>();
        int ongoingCount = 0;
        int skuCount = 0;
        int totalStock = 0;
        int soldCount = 0;
        int successOrderCount = 0;
        BigDecimal paidAmount = BigDecimal.ZERO;

        for (SeckillActivity activity : activities) {
            List<SeckillSkuVO> skus = seckillSkuMapper
                    .selectDetailByActivityId(activity.getId());
            int activitySold = 0;
            for (SeckillSkuVO sku : skus) {
                int sold = sku.getTotalStock() - sku.getStock();
                sku.setSoldCount(sold);
                activitySold += sold;
                totalStock += sku.getTotalStock();
            }

            String phase = phaseOf(activity);
            if ("ONGOING".equals(phase)) {
                ongoingCount++;
            }
            if (activity.getMerchantId() != null && activity.getMerchantId() > 0) {
                merchantIds.add(activity.getMerchantId());
            }

            int activitySuccess = seckillOrderMapper
                    .countSuccessByActivity(activity.getId());
            BigDecimal activityPaid = seckillOrderMapper
                    .sumPaidAmountByActivity(activity.getId());
            if (activityPaid == null) {
                activityPaid = BigDecimal.ZERO;
            }

            activityVOs.add(SeckillActivityVO.builder()
                    .id(activity.getId())
                    .merchantId(activity.getMerchantId())
                    .merchantName(merchantName(activity.getMerchantId()))
                    .title(activity.getTitle())
                    .startTime(activity.getStartTime())
                    .endTime(activity.getEndTime())
                    .status(activity.getStatus())
                    .phase(phase)
                    .serverTime(LocalDateTime.now())
                    .successOrderCount(activitySuccess)
                    .paidAmount(activityPaid)
                    .skus(skus)
                    .build());

            skuCount += skus.size();
            soldCount += activitySold;
            successOrderCount += activitySuccess;
            paidAmount = paidAmount.add(activityPaid);
        }

        return SeckillDashboardVO.builder()
                .activityCount(activities.size())
                .ongoingCount(ongoingCount)
                .merchantCount(merchantIds.size())
                .skuCount(skuCount)
                .totalStock(totalStock)
                .soldCount(soldCount)
                .successOrderCount(successOrderCount)
                .paidAmount(paidAmount)
                .activities(activityVOs)
                .build();
    }

    /**
     * 查询商家店铺名用于展示，商家 ID 为空或查询不到时统一返回「未知商家」
     *
     * @param merchantId 商家 ID，可为 null
     * @return 店铺名称
     */
    private String merchantName(Long merchantId) {
        if (merchantId == null || merchantId <= 0) {
            return "未知商家";
        }
        Merchant merchant = merchantMapper.selectMerchantById(merchantId);
        return merchant == null ? "未知商家" : merchant.getShopName();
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
