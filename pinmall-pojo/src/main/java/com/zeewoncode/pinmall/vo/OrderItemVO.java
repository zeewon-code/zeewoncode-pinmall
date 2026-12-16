package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 订单商品明细展示对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderItemVO implements Serializable {
    private Long id; // 订单明细id
    private Long skuId; // 商品规格id（用于再次购买）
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
    /** 明细小计金额（元） */
    private BigDecimal amount;
}
