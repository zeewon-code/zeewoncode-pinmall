package com.zeewoncode.pinmall.admin.service;

import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.UserVO;

/**
 * 平台用户管理业务接口
 */
public interface UserService {

    /**
     * 获取用户列表
     * @param userType
     * @param status
     * @param phoneKeyword
     * @param nicknameKeyword
     * @param page
     * @param size
     * @return
     */
    PageResult<UserVO> getUsersList(Integer userType, Integer status, String phoneKeyword,
                                    String nicknameKeyword, Integer page, Integer size);

    /**
     * 获取用户信息
     * @param userId
     * @return
     */
    UserVO getUserInfo(Long userId);

    /**
     *冻结 / 解冻用户
     * @param userId
     * @param status
     * @return
     */
    void updateUserStatus(Long userId, Integer status);
}
