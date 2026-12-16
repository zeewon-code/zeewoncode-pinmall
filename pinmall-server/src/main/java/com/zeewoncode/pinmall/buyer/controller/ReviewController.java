package com.zeewoncode.pinmall.buyer.controller;

import com.zeewoncode.pinmall.entity.OrderCard;
import com.zeewoncode.pinmall.vo.ReviewVO;
import com.zeewoncode.pinmall.entity.ReviewStat;
import com.zeewoncode.pinmall.dto.ReviewCreateDTO;
import com.zeewoncode.pinmall.dto.ReviewsListQueryDTO;
import com.zeewoncode.pinmall.security.LoginUser;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.result.Result;
import com.zeewoncode.pinmall.result.ReviewCreateResult;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * C端-评价模块
 */
@RestController
@RequestMapping("/api")
@Slf4j
public class ReviewController {

    /** 商品评价服务 */
    @Autowired
    private com.zeewoncode.pinmall.buyer.service.ReviewService reviewService;

    /**
     * 获取评价列表
     * @param id
     * @param req
     * @return
     */
    @GetMapping("/spu/{id}/reviews")
    public Result<PageResult<ReviewVO>> getReviewList(@PathVariable Long id,
                                                    ReviewsListQueryDTO req) {
        log.info("获取评价列表:{},{}", id, req);
        return Result.success(reviewService.getReviewList(id, req));
    }

    /**
     * 获取评价统计
     * @param id
     * @return
     */
    @GetMapping("/spu/{id}/reviews/stat")
    public Result<ReviewStat> getReviewStat(@PathVariable Long id) {
        log.info("统计商品id：{}的商品评分分布", id);
        return Result.success(reviewService.getReviewStat(id));
    }

    /**
     * 获取待评价订单列表
     * @param page
     * @param size
     * @return
     */
    @GetMapping("/orders/unreviewed")
    public Result<PageResult<OrderCard>> getUnreviewedOrders(@RequestParam(defaultValue = "1") Integer page,
                                                             @RequestParam(defaultValue = "10") Integer size,
                                                             @AuthenticationPrincipal LoginUser loginUser) {
        log.info("获取待评价订单列表");
        return Result.success(reviewService.getUnreviewedOrders(page, size, loginUser.getUserId()));
    }

    /**
     * 发表评价
     * @param req
     * @return
     */
    @PostMapping("/reviews")
    public Result<ReviewCreateResult> addReview(@RequestBody @Valid ReviewCreateDTO req,
                                                @AuthenticationPrincipal LoginUser loginUser) {
        log.info("发表评价:{}", req);
        return Result.success(reviewService.addReview(req, loginUser.getUserId()));
    }

    /**
     * 我的评价记录
     * @param rating
     * @param page
     * @param size
     * @return
     */
    @GetMapping("/reviews/my")
    public Result<PageResult<ReviewVO>> getMyReviews(@RequestParam(required = false) Integer rating,
                                                     @RequestParam(defaultValue = "1") Integer page,
                                                     @RequestParam(defaultValue = "10") Integer size,
                                                     @AuthenticationPrincipal LoginUser loginUser) {
        log.info("获取我的评价记录, rating:{}, page:{}, size:{}", rating, page, size);
        return Result.success(reviewService.getMyReviews(page, size, rating, loginUser.getUserId()));
    }
}
