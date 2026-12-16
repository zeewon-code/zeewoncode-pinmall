package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 低库存sku
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class LowStockSkus implements Serializable {

    /** 商品 SKU ID */
    private Long skuId;
    /** 商品 SPU ID */
    private Long spuId;
    /** 商品标题 */
    private String title;
    /** 规格描述 */
    private String specs;
    private Integer stock; // stock <= 10低库存
}
