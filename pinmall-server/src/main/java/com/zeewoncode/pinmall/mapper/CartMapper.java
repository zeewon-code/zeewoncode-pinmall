package com.zeewoncode.pinmall.mapper;

import com.zeewoncode.pinmall.entity.CartItem;
import org.apache.ibatis.annotations.*;
import java.util.List;

/**
 * 购物车数据访问接口
 */
@Mapper
public interface CartMapper {
    /**
     * 根据用户ID和skuId查询购物车列表
     * @param userId
     * @param skuId
     * @return
     */
    @Select("SELECT * FROM cart_item WHERE user_id = #{userId} AND sku_id = #{skuId}")
    List<CartItem> selectCartItemByUserIdAndSkuId(Long userId, Long skuId);


    /**
     * 根据用户ID查询购物车列表
     * @param userId
     * @return
     */
    @Select("SELECT * FROM cart_item WHERE user_id = #{userId}")
    List<CartItem> selectCartItemByUserId(Long userId);

    /**
     * 更新购物车项
     * @param cartItem
     */
    int updateCartItem(CartItem cartItem);

    /**
     * 插入购物车项
     * @param cartItem
     */
    @Insert("INSERT INTO cart_item (sku_id, quantity, selected, spu_id, user_id) " +
            "VALUES (#{skuId}, #{quantity}, #{selected}, #{spuId}, #{userId})")
    int insert(CartItem cartItem);

    /**
     * 更新购物车项数量
     * @param cartItemId
     * @param quantity
     * @param userId
     */
    @Update("UPDATE cart_item SET quantity = #{quantity} WHERE id = #{cartItemId} AND user_id = #{userId}")
    int updateCartQuantity(@Param("cartItemId") Long cartItemId,
                           @Param("quantity") Integer quantity,
                           @Param("userId") Long userId);

    /**
     * 根据ID更新购物车项选中状态
     * @param cartItemIds
     * @param selected
     * @param userId
     */
    int updateCartSelectByIds(@Param("cartItemIds") List<Long> cartItemIds,
                              @Param("selected") Integer selected,
                              @Param("userId") Long userId);

    /**
     * 根据ID删除购物车项
     * @param cartItemId
     * @param userId
     */
    @Delete("DELETE FROM cart_item WHERE id = #{cartItemId} AND user_id = #{userId}")
    int deleteCartById(@Param("cartItemId") Long cartItemId, @Param("userId") Long userId);

    /**
     * 根据用户ID删除已勾选购物车项
     * @param userId
     */
    @Delete("DELETE FROM cart_item WHERE user_id = #{userId} AND selected = 1")
    int deleteCartBySelected(Long userId);

    /**
     * 根据用户ID和SKU ID删除购物车项
     * @param userId
     * @param skuId
     */
    @Delete("DELETE FROM cart_item WHERE user_id = #{userId} AND sku_id = #{skuId}")
    int deleteCartItemsByUserIdAndSkuId(Long userId, Long skuId);

    /**
     * 根据用户ID和SKU ID列表删除购物车项
     * @param userId
     * @param skuIds
     */
    int deleteCartItemsByUserIdAndSkuIds(Long userId, List<Long> skuIds);
}
