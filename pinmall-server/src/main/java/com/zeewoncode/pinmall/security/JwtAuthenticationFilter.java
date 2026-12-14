package com.zeewoncode.pinmall.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zeewoncode.pinmall.cache.UserAuthCacheService;
import com.zeewoncode.pinmall.constant.DeleteFlagConstant;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.constant.StatusConstant;
import com.zeewoncode.pinmall.dto.UserAuthInfo;
import com.zeewoncode.pinmall.result.Result;
import com.zeewoncode.pinmall.utils.JwtUtil;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 从 Authorization: Bearer xxx 中解析 JWT，
 * 认证成功后写入 SecurityContext
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String HEADER = "Authorization";
    private static final String PREFIX = "Bearer ";

    private final JwtUtil jwtUtil;
    private final UserAuthCacheService userAuthCacheService;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(JwtUtil jwtUtil,
                                   UserAuthCacheService userAuthCacheService,
                                   ObjectMapper objectMapper) {
        this.jwtUtil = jwtUtil;
        this.userAuthCacheService = userAuthCacheService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        // 登录、注册、验证码接口不参与 token 校验
        if (request.getRequestURI().startsWith("/api/auth/")) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            String header = request.getHeader(HEADER);
            if (header != null && header.toLowerCase().startsWith(PREFIX.toLowerCase())) {
                String token = header.substring(PREFIX.length()).trim();
                Claims claims = jwtUtil.parseToken(token);
                if (claims != null) {
                    Long userId = JwtUtil.getUserId(claims);
                    if (userId != null) {
                        // 用户鉴权信息优先读缓存，未命中再查库
                        UserAuthInfo user = userAuthCacheService.get(userId);

                        // 用户被删除或已冻结
                        if (user == null
                                || StatusConstant.DISABLE.equals(user.getStatus())
                                || Integer.valueOf(DeleteFlagConstant.DELETED).equals(user.getDeletedFlag())) {
                            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            response.setContentType("application/json;charset=UTF-8");
                            response.getWriter().write(objectMapper.writeValueAsString(
                                    Result.error(ErrorCode.UNAUTHORIZED, "账号已被冻结或不存在")));
                            return;
                        }

                        LoginUser loginUser = new LoginUser(userId, user.getUserType());
                        UsernamePasswordAuthenticationToken authentication =
                                new UsernamePasswordAuthenticationToken(
                                        loginUser, null, loginUser.getAuthorities());

                        SecurityContextHolder.getContext().setAuthentication(authentication);
                    }
                }
            }
            filterChain.doFilter(request, response);
        } finally {
            // 必须清理，避免线程池复用导致串号
            SecurityContextHolder.clearContext();
        }
    }
}