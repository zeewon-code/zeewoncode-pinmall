package com.zeewoncode.pinmall.merchant.service;

import com.zeewoncode.pinmall.vo.ReviewVO;
import com.zeewoncode.pinmall.entity.ReviewStat;
import com.zeewoncode.pinmall.result.PageResult;

/**
 * 商家评价管理业务接口
 */
public interface ReviewService {
    /**
     * 本店商品评价列表
     * @param spuId
     * @param rating
     * @param page
     * @param size
     * @param userId
     * @return
     */
    PageResult<ReviewVO> getReviewList(Long spuId, Integer rating, Integer page, Integer size, Long userId);

    /**
     * 本店商品评价统计
     * @param userId
     * @return
     */
    ReviewStat getReviewStat(Long userId);

}
