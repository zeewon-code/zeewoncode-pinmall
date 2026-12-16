package com.zeewoncode.pinmall.entity;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 商品评价实体，对应 product_review 表
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ProductReview {

    /** 主键 ID */
    private Long id;
    /** 订单 ID */
    private Long orderId;
    /** 订单商品明细 ID */
    private Long orderItemId;
    /** 用户 ID */
    private Long userId;
    /** SPU ID */
    private Long spuId;
    /** 评分 */
    private Integer rating;
    /** 评价内容 */
    private String content;
    /** 评价图片（JSON 数组） */
    private String images;
    /** 创建时间 */
    private LocalDateTime createdAt;

}
