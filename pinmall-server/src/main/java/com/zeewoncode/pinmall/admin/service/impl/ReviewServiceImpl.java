package com.zeewoncode.pinmall.admin.service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.vo.ReviewVO;
import com.zeewoncode.pinmall.entity.Spu;
import com.zeewoncode.pinmall.admin.service.ReviewService;
import com.zeewoncode.pinmall.mapper.ReviewMapper;
import com.zeewoncode.pinmall.mapper.SpuMapper;
import com.zeewoncode.pinmall.result.PageResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 平台评价管理业务实现
 */
@Service
public class ReviewServiceImpl implements ReviewService {

    /** 商品数据访问 */
    @Autowired
    private SpuMapper spuMapper;
    /** 评价数据访问 */
    @Autowired
    private ReviewMapper reviewMapper;


    /**
     * 全平台评价列表
     * @param spuId
     * @param keyword
     * @param rating
     * @param page
     * @param size
     * @return
     */
    @Override
    public PageResult<ReviewVO> reviewList(Long spuId, String keyword, Integer rating, Integer page, Integer size) {
        if (spuId != null) {
            Spu spuById = spuMapper.getSpuById(spuId);
            if (spuById == null || spuById.getDeletedFlag() != 0) {
                throw new BaseException(ErrorCode.SPU_NOT_EXIST);
            }
        }
        PageHelper.startPage(page, size);
        List<ReviewVO> reviewList = reviewMapper.selectReviewListBySpuIdAndKeywordAndRating(spuId, keyword, rating);
        PageInfo<ReviewVO> pageInfo = new PageInfo<>(reviewList);
        if (reviewList.isEmpty()) {
            return PageResult.empty(pageInfo);
        }
        return PageResult.of(pageInfo, reviewList);
    }


    /**
     * 删除违规评价
     * @param id
     * @return
     */
    @Override
    public void deleteReview(Long id) {
        if (reviewMapper.deleteById(id) <= 0) {
            throw new BaseException(ErrorCode.REVIEW_DELETE_FAILED);
        }
    }
}
