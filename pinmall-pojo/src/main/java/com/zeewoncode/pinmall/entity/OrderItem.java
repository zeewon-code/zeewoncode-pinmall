package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单商品明细实体，对应 order_item 表
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderItem implements Serializable {

    /** 主键 ID */
    private Long id;
    /** 订单 ID */
    private Long orderId;
    /** SPU ID */
    private Long spuId;
    /** SKU ID */
    private Long skuId;
    /** 商品标题 */
    private String title;
    /** 规格描述 */
    private String specs;
    /** 商品图片 URL */
    private String image;
    /** 成交单价（元） */
    private BigDecimal price;
    /** 购买数量 */
    private Integer quantity;
    /** 小计金额（元） */
    private BigDecimal amount;
    /** 创建时间 */
    private LocalDateTime createAt;
}
