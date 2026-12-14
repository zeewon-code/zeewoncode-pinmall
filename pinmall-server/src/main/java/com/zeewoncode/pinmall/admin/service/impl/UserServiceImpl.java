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

@Service
@Slf4j
public class UserServiceImpl implements UserService {

    @Autowired
    private UserMapper userMapper;
    @Autowired
    private MerchantMapper merchantMapper;
    @Autowired
    private MerchantCacheEvictor merchantCacheEvictor;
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
        // 如果用户类型为商户，则更新店铺营业状态
        if (user.getUserType() == 2) {
            Merchant merchant = Merchant.builder().userId(userId).status(0).build();
            merchantMapper.update(merchant);
            Merchant merchantDb = merchantMapper.selectMerchantByUserId(userId);
            merchantCacheEvictor.evictStatusChange(merchantDb.getId());
        }
        if (userMapper.updateById(user) <= 0) {
            throw new BaseException(ErrorCode.USER_UPDATE_FAILED);
        }
        // 冻结 / 解冻后清理鉴权缓存，保证下一次请求立即读取最新状态
        userAuthCacheService.evict(userId);
    }

}
