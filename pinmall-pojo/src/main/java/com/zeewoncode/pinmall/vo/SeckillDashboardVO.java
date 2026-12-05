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

    private Integer activityCount;
    private Integer ongoingCount;
    private Integer merchantCount;
    private Integer skuCount;
    private Integer totalStock;
    private Integer soldCount;
    private Integer successOrderCount;
    private BigDecimal paidAmount;
    private List<SeckillActivityVO> activities;
}
