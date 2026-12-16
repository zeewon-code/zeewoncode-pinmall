package com.zeewoncode.pinmall.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 购物车条目实体，对应 cart_item 表
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CartItem implements Serializable {

    /** 主键 ID */
    private Long id;
    /** 用户 ID */
    private Long userId;
    /** SKU ID */
    private Long skuId;
    /** SPU ID */
    private Long spuId;
    /** 购买数量 */
    private Integer quantity;
    /** 是否选中 */
    private Integer selected;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;

}
