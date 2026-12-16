package com.zeewoncode.pinmall.buyer.service;

import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.exception.BaseException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.List;

/**
 * 验证码服务：基于 Redis 存储与 Lua 脚本实现验证码的原子生成与校验
 * <p>按场景（scene）隔离，每个手机号 60 秒内只能获取一次，验证码有效期 5 分钟，
 * 校验错误累计 5 次后自动作废</p>
 */
@Service
@RequiredArgsConstructor
public class VerificationCodeService {

    /** 验证码有效期 */
    private static final Duration CODE_TTL  = Duration.ofMinutes(5);
    /** 同一手机号获取验证码的限流间隔 */
    private static final Duration LIMIT_TTL = Duration.ofSeconds(60);
    /** 验证码最大校验失败次数 */
    private static final int MAX_ATTEMPTS = 5;

    /**
     * 生成验证码 Lua 脚本（原子操作）
     * KEYS[1]: limit_key, KEYS[2]: code_key, KEYS[3]: attempt_key
     * ARGV[1]: code, ARGV[2]: limit_ttl(秒), ARGV[3]: code_ttl(秒)
     * 返回: 1=成功, 0=触发限流
     */
    private static final String GENERATE_LUA = """
            if redis.call('EXISTS', KEYS[1]) == 1 then
                return 0
            end
            redis.call('SET', KEYS[1], '1', 'EX', tonumber(ARGV[2]))
            redis.call('SET', KEYS[2], ARGV[1], 'EX', tonumber(ARGV[3]))
            redis.call('DEL', KEYS[3])
            return 1
            """;

    /**
     * 校验验证码 Lua 脚本（原子操作）
     * KEYS[1]: code_key, KEYS[2]: attempt_key
     * ARGV[1]: input_code, ARGV[2]: max_attempts, ARGV[3]: code_ttl(秒)
     * 返回: 1=成功, 0=失败可重试, -1=验证码不存在, -2=超过最大尝试次数
     */
    private static final String VERIFY_LUA = """
            local stored = redis.call('GET', KEYS[1])
            if not stored then
                return -1
            end
            if stored == ARGV[1] then
                redis.call('DEL', KEYS[1])
                redis.call('DEL', KEYS[2])
                return 1
            end
            local attempts = redis.call('INCR', KEYS[2])
            if attempts == 1 then
                redis.call('EXPIRE', KEYS[2], tonumber(ARGV[3]))
            end
            if attempts >= tonumber(ARGV[2]) then
                redis.call('DEL', KEYS[1])
                redis.call('DEL', KEYS[2])
                return -2
            end
            return 0
            """;

    /** Redis 操作模板 */
    private final StringRedisTemplate redisTemplate;
    /** 安全随机数生成器，用于生成验证码 */
    private final SecureRandom random = new SecureRandom();

    // DefaultRedisScript 作为成员变量复用，Spring 自动缓存 SHA1，避免重复传输脚本体
    private final DefaultRedisScript<Long> generateScript = new DefaultRedisScript<>(GENERATE_LUA, Long.class);
    private final DefaultRedisScript<Long> verifyScript   = new DefaultRedisScript<>(VERIFY_LUA, Long.class);

    /**
     * 生成验证码，60 秒内同一手机号不能重复获取
     */

    public String generate(String phone) {
        return generate("register", phone);
    }
    /**
     * 按场景生成 6 位数字验证码
     * <p>限流、写码、清除旧错误次数通过 Lua 脚本原子完成，同一场景同一手机号
     * 60 秒内重复获取会抛出「验证码发送过于频繁」</p>
     *
     * @param scene 业务场景，如 register、reset
     * @param phone 手机号
     * @return 生成的验证码（当前项目直接返回给前端，便于学习/测试）
     */
    public String generate(String scene, String phone) {
        String code = String.format("%06d", random.nextInt(1_000_000));
        List<String> keys = List.of(
                "auth:code:limit:" + scene + ":" + phone,
                "auth:code:" + scene + ":" + phone,
                "auth:code:attempt:" + scene + ":" + phone
        );
        Long result = redisTemplate.execute(
                generateScript,
                keys,
                code,
                String.valueOf(LIMIT_TTL.getSeconds()),
                String.valueOf(CODE_TTL.getSeconds())
        );
        if (result == null || result != 1L) {
            throw new BaseException(ErrorCode.CODE_ERROR, "验证码发送过于频繁，请稍后再试");
        }
        return code;
    }


    /**
     * 校验验证码，成功后立即删除；错误次数超限直接作废
     */

    public boolean verify(String phone, String code) {
        return verify("register", phone, code);
    }
    /**
     * 按场景校验验证码
     * <p>校验成功立即删除验证码与错误计数，保证一次性使用；错误次数达到上限后
     * 验证码直接作废；验证码不存在或错误均返回 false</p>
     *
     * @param scene 业务场景，需与生成时一致
     * @param phone 手机号
     * @param code  用户输入的验证码
     * @return true=校验通过
     */
    public boolean verify(String scene, String phone, String code) {
        if (phone == null || code == null) {
            return false;
        }
        List<String> keys = List.of(
                "auth:code:" + scene + ":" + phone,
                "auth:code:attempt:" + scene + ":" + phone
        );
        Long result = redisTemplate.execute(
                verifyScript,
                keys,
                code,
                String.valueOf(MAX_ATTEMPTS),
                String.valueOf(CODE_TTL.getSeconds())
        );
        return Long.valueOf(1L).equals(result);
    }
}