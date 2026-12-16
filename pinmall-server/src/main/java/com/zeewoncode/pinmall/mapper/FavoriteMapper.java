package com.zeewoncode.pinmall.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 商品收藏数据访问接口
 */
@Mapper
public interface FavoriteMapper {

    /**
     * 收藏商品（重复收藏忽略）
     */
    @Insert("INSERT IGNORE INTO user_favorite (user_id, spu_id) VALUES (#{userId}, #{spuId})")
    int insert(Long userId, Long spuId);

    /**
     * 取消收藏
     */
    @Delete("DELETE FROM user_favorite WHERE user_id = #{userId} AND spu_id = #{spuId}")
    int delete(Long userId, Long spuId);

    /**
     * 是否已收藏
     */
    @Select("SELECT COUNT(*) FROM user_favorite WHERE user_id = #{userId} AND spu_id = #{spuId}")
    int count(Long userId, Long spuId);

    /**
     * 我的收藏商品 id 列表（按收藏时间倒序）
     */
    @Select("SELECT spu_id FROM user_favorite WHERE user_id = #{userId} ORDER BY created_at DESC, id DESC")
    List<Long> selectSpuIds(Long userId);
}
