package com.zeewoncode.pinmall.mapper;

import com.zeewoncode.pinmall.entity.ProductReview;
import com.zeewoncode.pinmall.vo.ReviewVO;
import com.zeewoncode.pinmall.dto.ReviewsListQueryDTO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 商品评价数据访问接口
 */
@Mapper
public interface ReviewMapper {
    /**
     * 根据spuId和查询条件获取评论列表
     * @param spuId
     * @param dto
     * @return
     */
    List<ReviewVO> selectReviewList(Long spuId, ReviewsListQueryDTO dto);


    /**
     * 根据spuId获取该商品的评分列表
     * @param spuId
     * @return
     */
    @Select("SELECT rating FROM product_review WHERE spu_id = #{spuId}")
    List<ReviewVO> selectReviewListBySpuId(Long spuId);

    /**
     * 添加评论
     * @param productReview
     * @return
     */
    int insert(ProductReview productReview);

    /**
     * 根据spuIds和评分获取评论列表
     * @param spuIds
     * @param rating
     * @return
     */
    List<ReviewVO> selectReviewListBySpuIds(List<Long> spuIds, Integer rating);

    /**
     * 根据spuIds获取评分列表
     * @param spuIds
     * @return
     */
    List<Integer> selectRatingBySpuIds(List<Long> spuIds);

    /**
     * 根据spuId、内容关键词和评分获取评论列表
     * @param spuId
     * @param keyword
     * @param rating
     * @return
     */
    List<ReviewVO> selectReviewListBySpuIdAndKeywordAndRating(Long spuId, String keyword, Integer rating);

    /**
     * 根据id删除评论
     * @param reviewId
     * @return
     */
    @Delete("DELETE FROM product_review WHERE id = #{reviewId}")
    int deleteById(Long reviewId);

    /**
     * 查询当前用户发表过的评价（可按评分筛选）
     * @param userId
     * @param rating
     * @return
     */
    List<ReviewVO> selectMyReviewList(@Param("userId") Long userId,
                                      @Param("rating") Integer rating);
}
