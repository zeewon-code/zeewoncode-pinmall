package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 秒杀商品（活动下的 SKU）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeckillSku implements Serializable {

    /** 主键 ID */
    private Long id;
    /** 秒杀活动 ID */
    private Long activityId;
    /** SKU ID */
    private Long skuId;
    /** 秒杀价（元） */
    private BigDecimal seckillPrice;
    /** 秒杀总库存 */
    private Integer totalStock;
    /** 可用库存 */
    private Integer availableStock;
    /** 每人限购数量 */
    private Integer perUserLimit;
    /** 是否已从普通 SKU 库存中划走，1 已预留 0 已归还 */
    private Integer reservedFlag;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
