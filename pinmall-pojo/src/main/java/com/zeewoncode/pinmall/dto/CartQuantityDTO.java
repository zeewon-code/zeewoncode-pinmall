package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 购物车商品数量修改请求参数
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CartQuantityDTO implements Serializable {

    /** 修改后的商品数量 */
    @Min(value = 1, message = "所修改的购物车商品数量至少为1")
    @NotNull(message = "所修改的购物车商品数量不能为空")
    private Integer quantity;
}
