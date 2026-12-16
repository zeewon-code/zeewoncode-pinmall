package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 秒杀活动展示
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeckillActivityVO implements Serializable {

    /** 秒杀活动 ID */
    private Long id;
    /** 商家 ID */
    private Long merchantId;
    /** 店铺名称 */
    private String merchantName;
    /** 活动标题 */
    private String title;
    /** 活动开始时间 */
    private LocalDateTime startTime;
    /** 活动结束时间 */
    private LocalDateTime endTime;
    /** 活动状态 */
    private Integer status;
    /** 活动阶段 */
    private String phase;
    /** 服务器当前时间 */
    private LocalDateTime serverTime;
    /** 秒杀成功订单数 */
    private Integer successOrderCount;
    /** 秒杀支付金额合计（元） */
    private BigDecimal paidAmount;
    /** 秒杀商品列表 */
    private List<SeckillSkuVO> skus;
}
