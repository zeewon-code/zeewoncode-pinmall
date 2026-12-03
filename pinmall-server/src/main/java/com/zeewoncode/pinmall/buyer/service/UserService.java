package com.zeewoncode.pinmall.buyer.service;

import com.zeewoncode.pinmall.dto.*;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.BalanceLogVO;
import com.zeewoncode.pinmall.vo.LoginVO;
import com.zeewoncode.pinmall.vo.ResetTokenVO;
import com.zeewoncode.pinmall.vo.UserVO;

import java.math.BigDecimal;

/**
 * C端-认证与用户模块
 */
public interface UserService {
    /**
     * 用户注册
     * @param registerDTO
     * @return
     */
    void register(RegisterDTO registerDTO);

    /**
     * 用户登录
     * @param loginDTO
     * @return
     */
    LoginVO login(LoginDTO loginDTO);

    /**
     * 获取当前用户信息
     * @param userId
     * @return
     */
    UserVO getById(Long userId);

    /**
     * 修改个人信息
     * @param updateProfileDTO
     * @param userId
     * @return
     */
    void updateProfile(UpdateProfileDTO updateProfileDTO, Long userId);

    /**
     * 修改密码
     * @param changePasswordDTO
     * @param userId
     * @return
     */
    void changePassword(ChangePasswordDTO changePasswordDTO, Long userId);

    /**
     * 获取重置密码验证码
     * @param phone
     * @return
     */
    String getResetCode(String phone);

    /**
     * 验证重置密码验证码
     * @param dto
     * @return
     */
    ResetTokenVO verifyResetCode(ResetVerifyDTO dto);

    /**
     * 重置密码
     * @param dto
     */
    void resetPassword(ResetPasswordDTO dto);

    /**
     * 查询当前用户余额
     * @param userId
     * @return
     */
    BigDecimal getBalance(Long userId);

    /**
     * 充值当前用户余额（学习项目：允许用户手动充值）
     * @param amount
     * @param userId
     * @return
     */
    BigDecimal rechargeBalance(BigDecimal amount, Long userId);

    /**
     * 查询当前用户余额流水
     * @param page
     * @param size
     * @param userId
     * @return
     */
    PageResult<BalanceLogVO> getBalanceLogs(Integer page, Integer size, Long userId);
}
