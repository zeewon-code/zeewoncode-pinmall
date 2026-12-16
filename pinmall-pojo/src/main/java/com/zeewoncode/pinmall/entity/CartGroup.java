package com.zeewoncode.pinmall.entity;

import com.zeewoncode.pinmall.vo.CartItemVO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 购物车分组实体，对应 cart_group 表
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CartGroup implements Serializable {

    /** 商家 ID */
    private Long merchantId;
    /** 店铺名称 */
    private String shopName;
    /** 购物车条目列表 */
    private List<CartItemVO> items;
}
