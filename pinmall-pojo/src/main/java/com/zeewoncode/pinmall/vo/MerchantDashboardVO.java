package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 商家端数据看板展示对象
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class MerchantDashboardVO implements Serializable {

    /** 今日销售额（元） */
    private BigDecimal todaySales;
    /** 今日订单数 */
    private Long todayOrderCount;
    /** 累计销售额（元） */
    private BigDecimal totalSales;
    /** 累计订单数 */
    private Long totalOrderCount;
    /** 待发货订单数 */
    private Long pendingShipCount;
    private List<LowStockSkus> lowStockSkus; // 低库存
}
