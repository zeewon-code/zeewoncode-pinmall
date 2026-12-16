package com.zeewoncode.pinmall.admin.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.entity.Merchant;
import com.zeewoncode.pinmall.entity.User;
import com.zeewoncode.pinmall.admin.service.UserService;
import com.zeewoncode.pinmall.cache.MerchantCacheEvictor;
import com.zeewoncode.pinmall.cache.UserAuthCacheService;
import com.zeewoncode.pinmall.mapper.MerchantMapper;
import com.zeewoncode.pinmall.mapper.UserMapper;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.UserVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 平台用户管理业务实现
 */
@Service
@Slf4j
public class UserServiceImpl implements UserService {

    /** 用户数据访问 */
    @Autowired
    private UserMapper userMapper;
    /** 商家数据访问 */
    @Autowired
    private MerchantMapper merchantMapper;
    /** 商家缓存清理器 */
    @Autowired
    private MerchantCacheEvictor merchantCacheEvictor;
    /** 用户认证缓存服务 */
    @Autowired
    private UserAuthCacheService userAuthCacheService;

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
    @Override
    public PageResult<UserVO> getUsersList(Integer userType, Integer status, String phoneKeyword,
                                           String nicknameKeyword, Integer page, Integer size) {
        PageHelper.startPage(page, size);
        List<UserVO> userVOS = userMapper.selectUsers(userType, status, phoneKeyword, nicknameKeyword);
        PageInfo<UserVO> userVOPageInfo = new PageInfo<>(userVOS);
        if (userVOS == null || userVOS.isEmpty()) {
            return PageResult.empty(userVOPageInfo);
        }
        return PageResult.of(userVOPageInfo, userVOS);
    }

    /**
     * 获取用户信息
     * @param userId
     * @return
     */
    @Override
    public UserVO getUserInfo(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BaseException(ErrorCode.USER_NOT_EXIST);
        }
        return BeanUtil.copyProperties(user, UserVO.class);
    }

    /**
     * 冻结 / 解冻用户
     * @param userId
     * @param status
     * @return
     */
    @Transactional
    @Override
    public void updateUserStatus(Long userId, Integer status) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BaseException(ErrorCode.USER_NOT_EXIST);
        }
        user.setStatus(status);
        // 冻结 / 解冻商户时刷新商品缓存，让买家端列表与详情实时反映账号状态
        if (user.getUserType() == 2) {
            Merchant merchantDb = merchantMapper.selectMerchantByUserId(userId);
            if (merchantDb != null) {
                merchantCacheEvictor.evictStatusChange(merchantDb.getId());
            }
        }
        if (userMapper.updateById(user) <= 0) {
            throw new BaseException(ErrorCode.USER_UPDATE_FAILED);
        }
        // 冻结 / 解冻后清理鉴权缓存，保证下一次请求立即读取最新状态
        userAuthCacheService.evict(userId);
    }

}
