package com.zeewoncode.pinmall.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zeewoncode.pinmall.cache.UserAuthCacheService;
import com.zeewoncode.pinmall.security.JsonAccessDeniedHandler;
import com.zeewoncode.pinmall.security.JsonAuthenticationEntryPoint;
import com.zeewoncode.pinmall.security.JwtAuthenticationFilter;
import com.zeewoncode.pinmall.utils.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Spring Security 配置：无状态 JWT 鉴权 + 按路径前缀区分管理员 / 商家 / 买家权限
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    /** JWT 解析工具 */
    private final JwtUtil jwtUtil;
    /** 用户鉴权信息缓存服务 */
    private final UserAuthCacheService userAuthCacheService;
    /** JSON 序列化工具 */
    private final ObjectMapper objectMapper;
    /** 未认证时的 JSON 401 处理器 */
    private final JsonAuthenticationEntryPoint authenticationEntryPoint;
    /** 权限不足时的 JSON 403 处理器 */
    private final JsonAccessDeniedHandler accessDeniedHandler;

    /**
     * 密码编码器，统一使用 BCrypt 算法
     *
     * @return 密码编码器
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 安全过滤器链：关闭 Session / CSRF / 默认登录页，按接口前缀配置角色权限，
     * 统一由 JSON 处理器返回 401 / 403，并在用户名密码过滤器之前接入 JWT 过滤器
     *
     * @param http HttpSecurity 构建器
     * @return 安全过滤器链
     * @throws Exception 构建过程中出现的异常
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // 前后端分离 + JWT，关闭 CSRF
                .csrf(csrf -> csrf.disable())
                // 关闭默认登录页和 HTTP Basic
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .logout(logout -> logout.disable())
                // 无状态，不使用 Session
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 1. 注册、登录、和上传文件：放行
                        .requestMatchers("/api/auth/**", "/uploads/**").permitAll()
                        // 2. 错误页、接口文档：放行，避免异常被 401 掩盖
                        .requestMatchers("/error", "/doc.html", "/webjars/**",
                                "/v3/api-docs/**", "/swagger-resources/**", "/favicon.ico").permitAll()
                        // 2.1 监控端点：健康检查与 Prometheus 抓取
                        .requestMatchers("/actuator/health", "/actuator/info",
                                "/actuator/prometheus").permitAll()
                        // 2. 上传文件：需要登录
                        .requestMatchers("/api/upload/**").authenticated()
                        // 3. A 端：管理员
                        .requestMatchers("/api/a/**").hasRole("ADMIN")
                        // 4. B 端：商家
                        .requestMatchers("/api/b/**").hasRole("BUSINESS")
                        // 5. 消息通知：买家和商家都可以查看自己的通知
                        .requestMatchers("/api/notifications", "/api/notifications/**")
                        .hasAnyRole("USER", "BUSINESS")
                        // 6. 当前用户资料：所有已登录角色都可以访问自己的
                        .requestMatchers("/api/users/me", "/api/users/me/**").authenticated()
                        // 7. 商品分类：买家和商家都需要（商家发布商品时选分类）
                        .requestMatchers("/api/categories").authenticated()
                        // 8. C 端其余接口（含开店申请 /api/shop/apply）：买家
                        .requestMatchers("/api/**").hasRole("USER")
                        // 9. 兜底：其他路径也要登录
                        .anyRequest().authenticated()
                )
                .exceptionHandling(eh -> eh
                        .authenticationEntryPoint(authenticationEntryPoint) // 401
                        .accessDeniedHandler(accessDeniedHandler)           // 403
                )
                // JWT 过滤器放在用户名密码过滤器之前
                .addFilterBefore(new JwtAuthenticationFilter(jwtUtil, userAuthCacheService, objectMapper),
                        UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}