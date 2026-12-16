package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 退款商品明细实体，对应 refund_item 表
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefundItem {

    /** 主键 ID */
    private Long id;
    /** 退款单 ID */
    private Long refundId;
    /** 订单商品明细 ID */
    private Long orderItemId;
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
    /** 单价（元） */
    private BigDecimal price;
    /** 退款数量 */
    private Integer quantity;
    /** 退款金额（元） */
    private BigDecimal amount;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
