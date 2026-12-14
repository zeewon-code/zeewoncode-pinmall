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

    private static final Duration TTL = Duration.ofMinutes(5);
    private static final TypeReference<UserAuthInfo> TYPE = new TypeReference<>() {
    };

    private final CacheClient cacheClient;
    private final UserMapper userMapper;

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

    public void evict(Long userId) {
        if (userId == null) {
            return;
        }
        cacheClient.deleteAfterCommit(CacheKeys.userAuth(userId));
    }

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
