package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 购物车添加商品请求参数
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CartAddDTO implements Serializable {

    /** 加入购物车的商品规格（SKU）ID */
    private Long skuId;
    /** 加入数量 */
    @Min(value = 1, message = "数量必须大于等于1")
    @NotNull(message = "数量不能为空")
    private Integer quantity;
}
