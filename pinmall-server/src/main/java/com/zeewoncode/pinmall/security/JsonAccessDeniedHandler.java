package com.zeewoncode.pinmall.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.result.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 已登录但角色不匹配：返回 403
 */
@Component
@RequiredArgsConstructor
public class JsonAccessDeniedHandler implements AccessDeniedHandler {

    /** JSON 序列化工具 */
    private final ObjectMapper objectMapper;

    /**
     * 已登录但无权限时返回 JSON 格式的 403 响应
     *
     * @param request               当前请求
     * @param response              当前响应
     * @param accessDeniedException 权限拒绝异常
     * @throws IOException 写出响应体失败时抛出
     */
    @Override
    public void handle(HttpServletRequest request,
                       HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(
                objectMapper.writeValueAsString(Result.error(ErrorCode.FORBIDDEN)));
    }
}