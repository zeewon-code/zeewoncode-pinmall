package com.zeewoncode.pinmall.buyer.service;

import com.zeewoncode.pinmall.entity.SpuCard;
import com.zeewoncode.pinmall.result.PageResult;

/**
 * 买家商品收藏业务接口
 */
public interface FavoriteService {

    /**
     * 收藏 / 取消收藏
     */
    void addFavorite(Long spuId, Long userId);

    void removeFavorite(Long spuId, Long userId);

    /**
     * 是否已收藏
     */
    boolean isFavorited(Long spuId, Long userId);

    /**
     * 我的收藏列表
     */
    PageResult<SpuCard> getFavorites(Integer page, Integer size, Long userId);
}
