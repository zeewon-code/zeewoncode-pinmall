package com.zeewoncode.pinmall.buyer.service;

import com.zeewoncode.pinmall.dto.CartAddDTO;
import com.zeewoncode.pinmall.dto.CartQuantityDTO;
import com.zeewoncode.pinmall.dto.CartSelectDTO;
import com.zeewoncode.pinmall.vo.CartVO;

/**
 * 买家购物车业务接口
 */
public interface CartService {
    /**
     * 查看购物车列表
     * @return
     */
    CartVO getCartList(Long userId);

    /**
     * 添加购物车
     * @param req
     */
    void addCart(CartAddDTO req, Long userId);

    /**
     * 更新购物车数量
     * @param cartItemId
     * @param req
     * @param userId
     */
    void updateCartQuantity(Long cartItemId, CartQuantityDTO req, Long userId);

    /**
     * 选中或取消选中购物车
     * @param req
     * @param userId
     */
    void selectCart(CartSelectDTO req, Long userId);

    /**
     * 删除购物车
     * @param cartItemId
     * @param userId
     */
    void deleteCart(Long cartItemId, Long userId);

    /**
     * 清空已勾选购物车条目
     */
    void deleteCartBySelected(Long userId);
}
