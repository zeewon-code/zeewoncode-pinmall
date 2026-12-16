package com.zeewoncode.pinmall.merchant.controller;


import com.zeewoncode.pinmall.vo.ReviewVO;
import com.zeewoncode.pinmall.entity.ReviewStat;
import com.zeewoncode.pinmall.security.LoginUser;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * B端-评价模块
 */
@RestController
@RequestMapping("/api/b/reviews")
@Slf4j
public class ReviewController {
    /** 商家评价业务 */
    @Autowired
    private com.zeewoncode.pinmall.merchant.service.ReviewService reviewService;

    /**
     * 本店商品评价列表
     * @param spuId
     * @param rating
     * @param page
     * @param size
     * @return
     */
    @GetMapping
    public Result<PageResult<ReviewVO>> getReviewList(
            @RequestParam(required = false) Long spuId,
            @RequestParam(required = false) Integer rating,
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "10") Integer size,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        log.info("spuId:{}, rating:{}, page:{}, size:{}", spuId, rating, page, size);
        return Result.success(reviewService.getReviewList(spuId, rating, page, size, loginUser.getUserId()));
    }

    /**
     * 本店商品评价统计
     * @return
     */
    @GetMapping("/stat")
    public Result<ReviewStat> getReviewStat(@AuthenticationPrincipal LoginUser loginUser) {
        log.info("本店商品评价统计");
        return Result.success(reviewService.getReviewStat(loginUser.getUserId()));
    }
}
