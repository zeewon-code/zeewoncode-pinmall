package com.zeewoncode.pinmall.vo;

import com.zeewoncode.pinmall.entity.CartGroup;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

import java.io.Serializable;


/**
 * 购物车展示对象
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CartVO implements Serializable {

    /** 购物车选中商品金额合计（元） */
    private BigDecimal totalAmount;
    /** 按店铺分组的购物车条目列表 */
    private List<CartGroup> groups;

}
