package com.zeewoncode.pinmall.buyer.service;

import com.zeewoncode.pinmall.entity.SpuCard;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.ShopVO;

/**
 * C端店铺浏览
 */
public interface ShopService {

    /**
     * 搜索可售店铺
     * @param keyword 店铺名关键字
     * @param page 页码
     * @param size 每页数量
     * @return
     */
    PageResult<ShopVO> searchShops(String keyword, Integer page, Integer size);

    /**
     * 查询店铺详情
     * @param id 店铺id
     * @return
     */
    ShopVO getShopDetail(Long id);

    /**
     * 查询店铺在售商品
     * @param id 店铺id
     * @param page 页码
     * @param size 每页数量
     * @param sort 排序方式
     * @return
     */
    PageResult<SpuCard> getShopSpus(Long id, Integer page, Integer size, String sort);
}
