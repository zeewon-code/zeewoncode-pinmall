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

    /** 秒杀商品 ID */
    private Long seckillSkuId;
    /** 秒杀活动 ID */
    private Long activityId;
    /** 商品 SKU ID */
    private Long skuId;
    /** 商品 SPU ID */
    private Long spuId;
    /** 商品标题 */
    private String title;
    /** 规格描述 */
    private String specs;
    /** 商品图片地址 */
    private String image;
    /** 商品原价（元） */
    private BigDecimal originalPrice;
    /** 秒杀价（元） */
    private BigDecimal seckillPrice;
    /** 当前剩余库存 */
    private Integer stock;
    /** 秒杀总库存 */
    private Integer totalStock;
    /** 已售数量 */
    private Integer soldCount;
    /** 每人限购数量 */
    private Integer perUserLimit;
}
