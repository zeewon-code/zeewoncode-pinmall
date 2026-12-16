package com.zeewoncode.pinmall.buyer.service;

import com.zeewoncode.pinmall.entity.OrderCard;
import com.zeewoncode.pinmall.vo.ReviewVO;
import com.zeewoncode.pinmall.entity.ReviewStat;
import com.zeewoncode.pinmall.dto.ReviewCreateDTO;
import com.zeewoncode.pinmall.dto.ReviewsListQueryDTO;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.result.ReviewCreateResult;

/**
 * 买家商品评价业务接口
 */
public interface ReviewService {
    /**
     * 获取评价列表
     * @param spuId
     * @param req
     * @return
     */
    PageResult<ReviewVO> getReviewList(Long spuId, ReviewsListQueryDTO req);

    /**
     * 获取商品评价统计
     * @param spuId
     * @return
     */
    ReviewStat getReviewStat(Long spuId);

    /**
     * 获取待评价订单列表
     * @param page
     * @param size
     * @param userId
     * @return
     */
    PageResult<OrderCard> getUnreviewedOrders(Integer page, Integer size, Long userId);

    /**
     * 发表评价
     * @param req
     * @param userId
     * @return
     */
    ReviewCreateResult addReview(ReviewCreateDTO req, Long userId);

    /**
     * 我的评价记录
     * @param page
     * @param size
     * @param rating
     * @param userId
     * @return
     */
    PageResult<ReviewVO> getMyReviews(Integer page, Integer size, Integer rating, Long userId);
}
