package com.zeewoncode.pinmall.security;

import com.zeewoncode.pinmall.constant.UserTypeConstant;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * 登录用户信息载体，仅保存用户 ID 与用户类型，
 * 供 JWT 认证后写入 SecurityContext 使用
 */
public class LoginUser implements UserDetails {

    /** 用户 ID */
    private final Long userId;
    /** 用户类型：1 买家、2 商家、9 管理员 */
    private final Integer userType;

    /**
     * 构造登录用户
     *
     * @param userId   用户 ID
     * @param userType 用户类型：1 买家、2 商家、9 管理员
     */
    public LoginUser(Long userId, Integer userType) {
        this.userId = userId;
        this.userType = userType;
    }

    /**
     * 获取用户 ID
     *
     * @return 用户 ID
     */
    public Long getUserId() {
        return userId;
    }

    /**
     * 获取用户类型
     *
     * @return 用户类型：1 买家、2 商家、9 管理员
     */
    public Integer getUserType() {
        return userType;
    }

    /**
     * userType：1 买家、2 商家、9 管理员
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        if (userType == null) {
            return List.of();
        }
        return switch (userType) {
            case UserTypeConstant.USER_TYPE_ADMIN -> List.of(new SimpleGrantedAuthority("ROLE_ADMIN"));
            case UserTypeConstant.USER_TYPE_BUSINESS -> List.of(new SimpleGrantedAuthority("ROLE_BUSINESS"));
            case UserTypeConstant.USER_TYPE_USER -> List.of(new SimpleGrantedAuthority("ROLE_USER"));
            // 非法用户类型：不授予任何权限，后续 hasRole 校验会返回 403
            default -> List.of();
        };
    }

    /**
     * JWT 认证场景无密码，固定返回 null
     *
     * @return 密码
     */
    @Override
    public String getPassword() {
        return null;
    }

    /**
     * 以用户 ID 作为用户名
     *
     * @return 用户 ID 字符串
     */
    @Override
    public String getUsername() {
        return String.valueOf(userId);
    }

    /**
     * 账号永不过期
     *
     * @return 恒为 true
     */
    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    /**
     * 账号不锁定（冻结状态由 JWT 过滤器单独校验）
     *
     * @return 恒为 true
     */
    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    /**
     * 凭证永不过期
     *
     * @return 恒为 true
     */
    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    /**
     * 账号默认可用
     *
     * @return 恒为 true
     */
    @Override
    public boolean isEnabled() {
        return true;
    }
}