package com.housekeeping.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 令牌黑名单。
 * 优先写 Redis（TTL 与令牌剩余有效期一致）；Redis 不可用时降级为进程内 Map，
 * 保证单机演示环境在没起 Redis 的情况下也能正常退出登录。
 */
@Component
public class TokenStore {

    private static final Logger log = LoggerFactory.getLogger(TokenStore.class);
    private static final String PREFIX = "housekeeping:token:black:";

    private final StringRedisTemplate redis;
    private final Map<String, Long> local = new ConcurrentHashMap<>();
    private volatile boolean redisAvailable = true;

    public TokenStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void blacklist(String token, long seconds) {
        if (seconds <= 0) {
            return;
        }
        if (redisAvailable) {
            try {
                redis.opsForValue().set(PREFIX + token, "1",
                        java.time.Duration.ofSeconds(seconds));
                return;
            } catch (Exception e) {
                redisAvailable = false;
                log.warn("Redis 不可用，令牌黑名单降级为进程内存储：{}", e.getMessage());
            }
        }
        local.put(token, System.currentTimeMillis() + seconds * 1000);
    }

    public boolean isBlacklisted(String token) {
        if (redisAvailable) {
            try {
                return Boolean.TRUE.equals(redis.hasKey(PREFIX + token));
            } catch (Exception e) {
                redisAvailable = false;
                log.warn("Redis 不可用，改用进程内黑名单校验：{}", e.getMessage());
            }
        }
        Long expireAt = local.get(token);
        if (expireAt == null) {
            return false;
        }
        if (expireAt < System.currentTimeMillis()) {
            local.remove(token);
            return false;
        }
        return true;
    }
}
