package com.zeewoncode.pinmall.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zeewoncode.pinmall.dto.UserAuthInfo;
import com.zeewoncode.pinmall.entity.User;
import com.zeewoncode.pinmall.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 用户鉴权信息缓存：正常请求读 Redis，未命中再查库；
 * 冻结 / 解冻、用户角色变更时主动删除缓存，保证鉴权状态及时生效。
 */
@Service
@RequiredArgsConstructor
public class UserAuthCacheService {

    /** 鉴权信息缓存有效期 */
    private static final Duration TTL = Duration.ofMinutes(5);
    /** 鉴权信息反序列化类型 */
    private static final TypeReference<UserAuthInfo> TYPE = new TypeReference<>() {
    };

    /** 缓存客户端 */
    private final CacheClient cacheClient;
    /** 用户数据访问 */
    private final UserMapper userMapper;

    /**
     * 获取用户鉴权信息：先读缓存，未命中时加互斥锁回源数据库，防止缓存击穿
     *
     * @param userId 用户 ID
     * @return 鉴权信息，用户不存在返回 null
     */
    public UserAuthInfo get(Long userId) {
        if (userId == null) {
            return null;
        }
        return cacheClient.getWithMutex(
                CacheKeys.userAuth(userId),
                TYPE,
                TTL,
                () -> loadFromDb(userId));
    }

    /**
     * 删除用户鉴权缓存，事务提交后生效，保证冻结 / 解冻等变更及时被感知
     *
     * @param userId 用户 ID
     */
    public void evict(Long userId) {
        if (userId == null) {
            return;
        }
        cacheClient.deleteAfterCommit(CacheKeys.userAuth(userId));
    }

    /**
     * 缓存未命中时从数据库加载鉴权信息
     *
     * @param userId 用户 ID
     * @return 鉴权信息，用户不存在返回 null
     */
    private UserAuthInfo loadFromDb(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            return null;
        }
        return UserAuthInfo.builder()
                .id(user.getId())
                .userType(user.getUserType())
                .status(user.getStatus())
                .deletedFlag(user.getDeletedFlag())
                .build();
    }
}
