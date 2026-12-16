package ermiao.travelserver.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.config.LlmProperties;
import ermiao.travelserver.entity.LlmCallLog;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.LlmCallLogMapper;
import ermiao.travelserver.service.LlmQuotaService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 每日 LLM 配额：Redis 原子计数（Lua），按自然日自动过期。
 * <p>
 * Redis 不可用时降级为统计 llm_call_log 当日记录数；降级期间并发不保证严格原子。
 */
@Service
@RequiredArgsConstructor
public class LlmQuotaServiceImpl implements LlmQuotaService {

    private static final Logger log = LoggerFactory.getLogger(LlmQuotaServiceImpl.class);
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final String KEY_PREFIX = "travel:llm:quota:";
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.BASIC_ISO_DATE;

    private static final DefaultRedisScript<Long> ACQUIRE_SCRIPT = new DefaultRedisScript<>("""
            local current = tonumber(redis.call('GET', KEYS[1]) or '0')
            if current >= tonumber(ARGV[1]) then
                return -1
            end
            current = redis.call('INCR', KEYS[1])
            if current == 1 then
                redis.call('EXPIRE', KEYS[1], tonumber(ARGV[2]))
            end
            return current
            """, Long.class);

    private static final DefaultRedisScript<Long> RELEASE_SCRIPT = new DefaultRedisScript<>("""
            local current = tonumber(redis.call('GET', KEYS[1]) or '0')
            if current <= 0 then
                return 0
            end
            return redis.call('DECR', KEYS[1])
            """, Long.class);

    private final StringRedisTemplate stringRedisTemplate;
    private final LlmCallLogMapper llmCallLogMapper;
    private final LlmProperties llmProperties;

    @Override
    public void acquire(Long userId) {
        int limit = llmProperties.getDailyQuota();
        if (limit <= 0) {
            return;
        }
        String key = quotaKey(userId);
        try {
            long ttlSeconds = secondsUntilTomorrow();
            Long result = stringRedisTemplate.execute(ACQUIRE_SCRIPT, List.of(key),
                    String.valueOf(limit), String.valueOf(ttlSeconds));
            if (result == null) {
                checkDatabaseQuota(userId, limit);
                return;
            }
            if (result < 0) {
                throw new BusinessException(ErrorCode.QUOTA_EXCEEDED);
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("Redis 配额检查失败，降级按 llm_call_log 计数: userId={}, reason={}",
                    userId, e.getMessage());
            checkDatabaseQuota(userId, limit);
        }
    }

    @Override
    public void release(Long userId) {
        if (llmProperties.getDailyQuota() <= 0) {
            return;
        }
        try {
            stringRedisTemplate.execute(RELEASE_SCRIPT, List.of(quotaKey(userId)));
        } catch (Exception e) {
            log.warn("归还 Redis 配额失败: userId={}, reason={}", userId, e.getMessage());
        }
    }

    private void checkDatabaseQuota(Long userId, int limit) {
        LocalDateTime todayStart = LocalDate.now(ZONE).atStartOfDay();
        long used = llmCallLogMapper.selectCount(Wrappers.<LlmCallLog>lambdaQuery()
                .eq(LlmCallLog::getUserId, userId)
                .ge(LlmCallLog::getCreatedAt, todayStart));
        if (used >= limit) {
            throw new BusinessException(ErrorCode.QUOTA_EXCEEDED);
        }
    }

    private String quotaKey(Long userId) {
        return KEY_PREFIX + userId + ":" + LocalDate.now(ZONE).format(DATE_FORMAT);
    }

    private long secondsUntilTomorrow() {
        ZonedDateTime now = ZonedDateTime.now(ZONE);
        ZonedDateTime tomorrowStart = now.toLocalDate().plusDays(1).atStartOfDay(ZONE);
        return Math.max(1, Duration.between(now, tomorrowStart).getSeconds());
    }
}
