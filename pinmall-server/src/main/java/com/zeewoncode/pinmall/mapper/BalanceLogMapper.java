package com.zeewoncode.pinmall.mapper;

import com.zeewoncode.pinmall.entity.BalanceLog;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 余额流水数据访问接口
 */
@Mapper
public interface BalanceLogMapper {

    @Insert("INSERT INTO balance_log (user_id, type, amount, balance_after, biz_type, biz_id, remark, created_at) " +
            "VALUES (#{userId}, #{type}, #{amount}, #{balanceAfter}, #{bizType}, #{bizId}, #{remark}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(BalanceLog log);

    @Select("SELECT * FROM balance_log WHERE user_id = #{userId} ORDER BY id DESC")
    List<BalanceLog> selectByUserId(Long userId);
}
