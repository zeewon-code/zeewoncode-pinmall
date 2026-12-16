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

    private Long id; // 商品 ID
    private Long categoryId; // 分类 ID
    private String title; // 商品标题
    private String subtitle; // 商品副标题
    private Long merchantId; // 店铺id
    private String shopName; // 店铺名称
    private String mainImage; // 商品主图地址
    private List<String> images; // 图集JSON数组
    private String details; // 图文详情（富文本/JSON）
    private Integer freeShipping; // 是否包邮 1是 0否
    private BigDecimal shippingFee; // 不包邮时的固定运费
    private Integer sales; // 销量
    private List<Sku> skus; // SKU 列表
    private List<GrouponDefine> groupons; // 拼团规则
}
