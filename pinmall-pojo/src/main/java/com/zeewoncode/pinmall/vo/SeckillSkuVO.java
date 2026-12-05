package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 秒杀商品展示
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeckillSkuVO implements Serializable {

    private Long seckillSkuId;
    private Long activityId;
    private Long skuId;
    private Long spuId;
    private String title;
    private String specs;
    private String image;
    private BigDecimal originalPrice;
    private BigDecimal seckillPrice;
    private Integer stock;
    private Integer totalStock;
    private Integer soldCount;
    private Integer perUserLimit;
}
