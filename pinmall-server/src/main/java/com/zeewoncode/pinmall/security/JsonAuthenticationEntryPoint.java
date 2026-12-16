package com.zeewoncode.pinmall.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.result.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 未登录 / token 缺失 / token 无效：返回 401
 */
@Component
@RequiredArgsConstructor
public class JsonAuthenticationEntryPoint implements AuthenticationEntryPoint {

    /** JSON 序列化工具 */
    private final ObjectMapper objectMapper;

    /**
     * 未认证时返回 JSON 格式的 401 响应
     *
     * @param request       当前请求
     * @param response      当前响应
     * @param authException 认证异常
     * @throws IOException 写出响应体失败时抛出
     */
    @Override
    public void commence(HttpServletRequest request,
                         HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(
                objectMapper.writeValueAsString(Result.error(ErrorCode.UNAUTHORIZED)));
    }
}