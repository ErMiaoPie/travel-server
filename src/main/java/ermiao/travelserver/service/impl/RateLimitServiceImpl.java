package ermiao.travelserver.service.impl;

import ermiao.travelserver.config.RateLimitProperties;
import ermiao.travelserver.service.RateLimitService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * 基于 Redis + Lua 的滑动窗口限流。
 * <p>
 * Lua 脚本保证"清理过期记录 + 计数 + 写入"原子执行，避免并发下的竞态。
 * Redis 不可用时降级放行并记录告警，保证接口可用性优先。
 */
@Service
@RequiredArgsConstructor
public class RateLimitServiceImpl implements RateLimitService {

    private static final Logger log = LoggerFactory.getLogger(RateLimitServiceImpl.class);

    private static final DefaultRedisScript<Long> SLIDING_WINDOW_SCRIPT = new DefaultRedisScript<>("""
            local key = KEYS[1]
            local now = tonumber(ARGV[1])
            local window = tonumber(ARGV[2])
            local limit = tonumber(ARGV[3])
            redis.call('ZREMRANGEBYSCORE', key, 0, now - window)
            local current = redis.call('ZCARD', key)
            if current >= limit then
                return 0
            end
            redis.call('ZADD', key, now, ARGV[4])
            redis.call('PEXPIRE', key, window)
            return 1
            """, Long.class);

    private final StringRedisTemplate stringRedisTemplate;
    private final RateLimitProperties rateLimitProperties;

    @Override
    public boolean tryAcquire(String key) {
        if (!rateLimitProperties.isEnabled() || rateLimitProperties.getLimit() <= 0) {
            return true;
        }
        try {
            long now = System.currentTimeMillis();
            long windowMs = Math.max(1, rateLimitProperties.getWindow().toMillis());
            String member = now + ":" + UUID.randomUUID();
            Long result = stringRedisTemplate.execute(
                    SLIDING_WINDOW_SCRIPT,
                    List.of(key),
                    String.valueOf(now),
                    String.valueOf(windowMs),
                    String.valueOf(rateLimitProperties.getLimit()),
                    member);
            return result == null || result == 1L;
        } catch (Exception e) {
            log.warn("Redis 限流执行失败，降级放行: key={}, reason={}", key, e.getMessage());
            return true;
        }
    }
}
