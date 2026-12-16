package com.zeewoncode.pinmall.mapper;

import com.zeewoncode.pinmall.entity.User;
import com.zeewoncode.pinmall.vo.UserVO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.util.List;

/**
 * 用户数据访问接口
 */
@Mapper
public interface UserMapper {

    /**
     * 查询买家信息
     * @param phone
     * @return
     */
    @Select("select * from user where phone = #{phone} and deleted_flag = 0")
    User selectByPhoneAndUser(String phone);

    /**
     * 插入用户信息
     * @param user
     */
    @Insert("insert into user (phone, password, nickname, status, user_type, deleted_flag, created_at, updated_at) " +
            "values (#{phone}, #{password}, #{nickname}, #{status}, #{userType}, #{deletedFlag}, #{createdAt}, #{updatedAt})")
    int insert(User user);

    /**
     * 根据id查询用户信息
     * @param userId
     * @return
     */
    @Select("select * from user where id = #{userId} and deleted_flag = 0")
    User selectById(Long userId);

    /**
     * 根据id更新用户信息
     * @param user
     */
    int updateById(User user);

    /**
     * 根据用户id列表查询用户信息
     * @param leaderUserIds
     * @return
     */
    List<User> selectUserByIds(List<Long> leaderUserIds);

    /**
     * 根据用户类型、状态、手机号关键字、昵称关键字查询用户信息
     * @param userType
     * @param status
     * @param phoneKeyword
     * @param nicknameKeyword
     * @return
     */
    List<UserVO> selectUsers(Integer userType, Integer status, String phoneKeyword, String nicknameKeyword);

    /**
     * 根据用户类型查询用户数量
     * @param userType
     * @return
     */
    @Select("select count(*) from user " +
            "where user_type = #{userType} and deleted_flag = 0")
    Long selectCountByUserType(Integer userType);

    /**
     * 查询用户余额
     */
    @Select("select balance from user where id = #{userId} and deleted_flag = 0")
    BigDecimal selectBalanceById(Long userId);

    /**
     * 扣减余额（余额充足才扣减，返回0表示余额不足）
     */
    @Update("update user set balance = balance - #{amount}, updated_at = now() " +
            "where id = #{userId} and deleted_flag = 0 and balance >= #{amount}")
    int deductBalance(@Param("userId") Long userId, @Param("amount") BigDecimal amount);

    /**
     * 增加余额（退款原路返回）
     */
    @Update("update user set balance = balance + #{amount}, updated_at = now() " +
            "where id = #{userId} and deleted_flag = 0")
    int addBalance(@Param("userId") Long userId, @Param("amount") BigDecimal amount);
}
