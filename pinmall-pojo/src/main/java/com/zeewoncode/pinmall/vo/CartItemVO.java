package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 购物车条目展示对象
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CartItemVO implements Serializable {

    /** 购物车条目 ID */
    private Long id;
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
    /** 商品单价（元） */
    private BigDecimal price;
    /** 购买数量 */
    private Integer quantity;
    /** 是否选中 */
    private Boolean selected;
}
