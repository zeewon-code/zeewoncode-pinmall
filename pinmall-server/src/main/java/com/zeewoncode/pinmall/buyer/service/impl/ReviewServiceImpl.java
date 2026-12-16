package com.zeewoncode.pinmall.buyer.service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.constant.RatingConstant;
import com.zeewoncode.pinmall.entity.*;
import com.zeewoncode.pinmall.buyer.service.ReviewService;
import com.zeewoncode.pinmall.mapper.OrderMapper;
import com.zeewoncode.pinmall.mapper.ReviewMapper;
import com.zeewoncode.pinmall.vo.ReviewVO;
import com.zeewoncode.pinmall.dto.ReviewCreateDTO;
import com.zeewoncode.pinmall.dto.ReviewsListQueryDTO;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.result.ReviewCreateResult;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 买家商品评价业务实现
 */
@Service
public class ReviewServiceImpl implements ReviewService {

    /** 评价数据访问 */
    @Autowired
    private ReviewMapper reviewMapper;
    /** 订单数据访问 */
    @Autowired
    private OrderMapper orderMapper;

    /**
     * 获取评价列表
     * @param spuId
     * @param req
     * @return
     */
    @Override
    public PageResult<ReviewVO> getReviewList(Long spuId, ReviewsListQueryDTO req) {
        PageHelper.startPage(req.getPage(), req.getSize());
        List<ReviewVO> reviewList = reviewMapper.selectReviewList(spuId, req);
        PageInfo<ReviewVO> pageInfo = new PageInfo<>(reviewList);
        if (reviewList.isEmpty()) {
            return PageResult.empty(pageInfo);
        }
        return PageResult.of(pageInfo, reviewList);
    }

    /**
     * 获取商品评价统计
     * @param id
     * @return
     */
    @Override
    public ReviewStat getReviewStat(Long id) {
        List<ReviewVO> ratingList =  reviewMapper.selectReviewListBySpuId(id);
        ReviewStat reviewStat = new ReviewStat();
        reviewStat.setTotal(ratingList.size());
        // 无评价时直接返回 0 分和全 0 分布，避免除零得到 NaN
        if (ratingList.isEmpty()) {
            reviewStat.setAvgRating(0.0);
            Map<String, Long> emptyDist = new HashMap<>();
            emptyDist.put(RatingConstant.RATING_1, 0L);
            emptyDist.put(RatingConstant.RATING_2, 0L);
            emptyDist.put(RatingConstant.RATING_3, 0L);
            emptyDist.put(RatingConstant.RATING_4, 0L);
            emptyDist.put(RatingConstant.RATING_5, 0L);
            reviewStat.setRatingDist(emptyDist);
            return reviewStat;
        }
        double ratingSum = ratingList.stream()
                .mapToDouble(ReviewVO::getRating)
                .sum();
        reviewStat.setAvgRating(ratingSum / ratingList.size());
        Map<Integer, Long> countMap = ratingList.stream()
                .collect(Collectors.groupingBy(r -> r.getRating(), Collectors.counting()));
        Map<String, Long> ratingDist = new HashMap<>();
        ratingDist.put(RatingConstant.RATING_1, countMap.getOrDefault(1, 0L));
        ratingDist.put(RatingConstant.RATING_2, countMap.getOrDefault(2, 0L));
        ratingDist.put(RatingConstant.RATING_3, countMap.getOrDefault(3, 0L));
        ratingDist.put(RatingConstant.RATING_4, countMap.getOrDefault(4, 0L));
        ratingDist.put(RatingConstant.RATING_5, countMap.getOrDefault(5, 0L));
        reviewStat.setRatingDist(ratingDist);
        return reviewStat;
    }

    /**
     * 获取待评价订单列表
     * @param page
     * @param size
     * @return
     */
    @Override
    public PageResult<OrderCard> getUnreviewedOrders(Integer page, Integer size, Long userId) {
        PageHelper.startPage(page, size);
        List<OrderCard> orderList = orderMapper.selectUnreviewedOrdersPage(userId);
        PageInfo<OrderCard> pageInfo = new PageInfo<>(orderList);
        if (orderList.isEmpty()) {
            return PageResult.empty(pageInfo);
        }
        return PageResult.of(pageInfo, orderList);
    }

    /**
     * 发表评价
     * @param req
     * @return
     */
    @Override
    public ReviewCreateResult addReview(ReviewCreateDTO req, Long userId) {
        Order order = orderMapper.selectOrderById(req.getOrderId());
        if (order == null) {
            throw new BaseException(ErrorCode.ORDER_NOT_EXIST);
        }
        if (order.getStatus() != 3) {
            throw new BaseException(ErrorCode.ORDER_STATUS_NOT_ALLOW_ADD_REVIEW);
        }
        ProductReview productReview = new ProductReview();
        BeanUtils.copyProperties(req, productReview);
        // DTO 的 images 是 List，实体是 JSON 字符串，BeanUtils 不会自动转换，需要显式序列化
        if (req.getImages() != null && !req.getImages().isEmpty()) {
            productReview.setImages(com.alibaba.fastjson.JSON.toJSONString(req.getImages()));
        }
        productReview.setUserId(userId);
        OrderItem orderItem = orderMapper.selectItemById(req.getOrderItemId());
        productReview.setSpuId(orderItem.getSpuId());
        productReview.setCreatedAt(LocalDateTime.now());
        if (reviewMapper.insert(productReview) != 1) {
            throw new BaseException(ErrorCode.REVIEW_ADD_FAILED);
        }
        ReviewCreateResult result = ReviewCreateResult.builder().reviewId(productReview.getId()).build();
        return result;
    }

    /**
     * 我的评价记录
     * @param page
     * @param size
     * @param rating
     * @param userId
     * @return
     */
    @Override
    public PageResult<ReviewVO> getMyReviews(Integer page, Integer size, Integer rating, Long userId) {
        PageHelper.startPage(page, size);
        List<ReviewVO> reviewList = reviewMapper.selectMyReviewList(userId, rating);
        PageInfo<ReviewVO> pageInfo = new PageInfo<>(reviewList);
        if (reviewList.isEmpty()) {
            return PageResult.empty(pageInfo);
        }
        return PageResult.of(pageInfo, reviewList);
    }
}
