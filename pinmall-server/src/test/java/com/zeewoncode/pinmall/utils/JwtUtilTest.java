package com.zeewoncode.pinmall.utils;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class JwtUtilTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef";

    @Test
    void generatedTokenCarriesUserIdAndUserType() {
        JwtUtil jwtUtil = jwtUtil(60_000L);

        String token = jwtUtil.generateToken(1001L, 1);
        Claims claims = jwtUtil.parseToken(token);

        assertThat(claims).isNotNull();
        assertThat(JwtUtil.getUserId(claims)).isEqualTo(1001L);
        assertThat(JwtUtil.getUserType(claims)).isEqualTo(1);
    }

    @Test
    void tamperedTokenReturnsNull() {
        JwtUtil jwtUtil = jwtUtil(60_000L);
        String token = jwtUtil.generateToken(1001L, 1);

        assertThat(jwtUtil.parseToken(token + "tampered")).isNull();
        assertThat(jwtUtil.parseToken("not-a-jwt")).isNull();
    }

    @Test
    void expiredTokenReturnsNull() {
        JwtUtil jwtUtil = jwtUtil(-1_000L);

        String token = jwtUtil.generateToken(1001L, 1);

        assertThat(jwtUtil.parseToken(token)).isNull();
    }

    private JwtUtil jwtUtil(long expireTime) {
        JwtUtil jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secretStr", SECRET);
        ReflectionTestUtils.setField(jwtUtil, "expireTime", expireTime);
        jwtUtil.initKey();
        return jwtUtil;
    }
}
