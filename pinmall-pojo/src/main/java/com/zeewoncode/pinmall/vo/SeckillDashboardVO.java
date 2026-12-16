package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 管理端秒杀数据看板
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeckillDashboardVO implements Serializable {

    /** 秒杀活动总数 */
    private Integer activityCount;
    /** 进行中的秒杀活动数 */
    private Integer ongoingCount;
    /** 参与秒杀的商家数 */
    private Integer merchantCount;
    /** 秒杀商品数 */
    private Integer skuCount;
    /** 秒杀总库存 */
    private Integer totalStock;
    /** 已售数量 */
    private Integer soldCount;
    /** 秒杀成功订单数 */
    private Integer successOrderCount;
    /** 秒杀支付金额合计（元） */
    private BigDecimal paidAmount;
    /** 秒杀活动列表 */
    private List<SeckillActivityVO> activities;
}
