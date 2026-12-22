package com.openrun.global.config;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Redis 분산 락용 Redisson 클라이언트.
 * openrun.lock 이 redis 로 시작할 때(redis, redis-wrong)만 만들어서,
 * 다른 방식으로 실행할 때는 Redis가 꺼져 있어도 서버가 뜨게 함.
 */
@Configuration
@ConditionalOnExpression("'${openrun.lock:none}'.startsWith('redis')")
public class RedissonConfig {

    @Value("${openrun.redis.address:redis://localhost:6379}")
    private String redisAddress;

    @Bean(destroyMethod = "shutdown")
    public RedissonClient redissonClient() {
        Config config = new Config();
        config.useSingleServer().setAddress(redisAddress);
        return Redisson.create(config);
    }
}
