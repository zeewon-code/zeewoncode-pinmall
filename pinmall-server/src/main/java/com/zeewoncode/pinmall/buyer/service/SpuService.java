package com.zeewoncode.pinmall.buyer.service;

import com.zeewoncode.pinmall.entity.SpuCard;
import com.zeewoncode.pinmall.entity.SpuDetail;
import com.zeewoncode.pinmall.dto.SpuListQueryDTO;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.CategoryNodeVO;

import java.util.List;
/**
 *  C端-商品浏览模块
 */
public interface SpuService {
    /**
     * 获取商品分类树
     * @return
     */
    List<CategoryNodeVO> getCategoryTree();

    /**
     * 获取商品列表
     * @param req
     * @return
     */
    PageResult<SpuCard> getSpuList(SpuListQueryDTO req);

    /**
     * 获取商品详情
     * @param spuId
     * @return
     */
    SpuDetail getSpuDetail(Long spuId);
}
