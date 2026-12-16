package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 创建订单的商品明细请求参数
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderItemDTO implements Serializable {

    /** 商品规格（SKU）ID */
    private Long skuId;
    /** 购买数量 */
    @Min(value = 1, message = "商品数量必须至少为1")
    private Integer quantity;
}
