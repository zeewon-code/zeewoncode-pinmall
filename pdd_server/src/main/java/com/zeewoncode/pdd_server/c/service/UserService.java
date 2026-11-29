package com.zeewoncode.pdd_server.c.service;

import com.zeewoncode.dto.*;
import com.zeewoncode.vo.LoginVO;
import com.zeewoncode.vo.ResetTokenVO;
import com.zeewoncode.vo.UserVO;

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
}
