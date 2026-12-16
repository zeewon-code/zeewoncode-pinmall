package com.zeewoncode.pinmall.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.DefaultRedisScript;

/**
 * 秒杀 Lua 脚本
 */
@Configuration
public class SeckillRedisConfig {

    /**
     * 预扣库存脚本：原子校验库存与用户重复购买，成功后扣减库存并记录用户
     *
     * @return 返回值为剩余库存或状态码（-1 售罄、-2 重复购买）的脚本对象
     */
    @Bean("seckillDeductScript")
    public DefaultRedisScript<Long> seckillDeductScript() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setLocation(new ClassPathResource("lua/seckill.lua"));
        script.setResultType(Long.class);
        return script;
    }

    /**
     * 回滚脚本：库存 +1 并移除用户购买标记，用于下单失败补偿
     *
     * @return 返回值为回滚后库存的脚本对象
     */
    @Bean("seckillRollbackScript")
    public DefaultRedisScript<Long> seckillRollbackScript() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setLocation(new ClassPathResource("lua/seckill_rollback.lua"));
        script.setResultType(Long.class);
        return script;
    }
}
