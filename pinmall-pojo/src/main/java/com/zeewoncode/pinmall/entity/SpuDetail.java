package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 商品详情实体类
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class SpuDetail implements Serializable {

    private Long id;
    private Long categoryId;
    private String title;
    private String subtitle;
    private Long merchantId; // 店铺id
    private String shopName; // 店铺名称
    private String mainImage;
    private List<String> images; // 图集JSON数组
    private String details; // 图文详情（富文本/JSON）
    private Integer freeShipping; // 是否包邮 1是 0否
    private BigDecimal shippingFee; // 不包邮时的固定运费
    private Integer sales;
    private List<Sku> skus;
    private List<GrouponDefine> groupons; // 拼团规则
}
