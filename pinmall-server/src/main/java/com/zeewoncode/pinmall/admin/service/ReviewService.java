package com.zeewoncode.pinmall.admin.service;

import com.zeewoncode.pinmall.vo.ReviewVO;
import com.zeewoncode.pinmall.result.PageResult;


/**
 * 平台评价管理业务接口
 */
public interface ReviewService {

    /**
     * 全平台评价列表
     * @param spuId
     * @param keyword
     * @param rating
     * @param page
     * @param size
     * @return
     */
    PageResult<ReviewVO> reviewList(Long spuId, String keyword, Integer rating, Integer page, Integer size);

    /**
     * 删除违规评价
     * @param id
     * @return
     */
    void deleteReview(Long id);
}
