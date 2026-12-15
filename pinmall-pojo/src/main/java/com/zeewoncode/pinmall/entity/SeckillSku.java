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

    private Long id;
    private Long activityId;
    private Long skuId;
    private BigDecimal seckillPrice;
    private Integer totalStock;
    private Integer availableStock;
    private Integer perUserLimit;
    /** 是否已从普通 SKU 库存中划走，1 已预留 0 已归还 */
    private Integer reservedFlag;
    private LocalDateTime createdAt;
}
