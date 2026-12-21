package ermiao.travelserver.service.impl;

import ermiao.travelserver.config.RateLimitProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RateLimitServiceImplTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    private RateLimitProperties properties;
    private RateLimitServiceImpl rateLimitService;

    @BeforeEach
    void setUp() {
        properties = new RateLimitProperties();
        properties.setEnabled(true);
        properties.setLimit(60);
        properties.setWindow(Duration.ofMinutes(1));
        rateLimitService = new RateLimitServiceImpl(stringRedisTemplate, properties);
    }

    @Test
    @SuppressWarnings("unchecked")
    void tryAcquire_allowed_returnsTrue() {
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList(),
                any(), any(), any(), any())).thenReturn(1L);

        boolean result = rateLimitService.tryAcquire("travel:rate:user:1");

        assertThat(result).isTrue();
        verify(stringRedisTemplate).execute(any(RedisScript.class),
                eq(List.of("travel:rate:user:1")),
                any(), eq("60000"), eq("60"), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void tryAcquire_denied_returnsFalse() {
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList(),
                any(), any(), any(), any())).thenReturn(0L);

        assertThat(rateLimitService.tryAcquire("travel:rate:user:1")).isFalse();
    }

    @Test
    @SuppressWarnings("unchecked")
    void tryAcquire_nullResult_returnsTrue() {
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList(),
                any(), any(), any(), any())).thenReturn(null);

        assertThat(rateLimitService.tryAcquire("travel:rate:user:1")).isTrue();
    }

    @Test
    @SuppressWarnings("unchecked")
    void tryAcquire_redisError_degradesToAllow() {
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList(),
                any(), any(), any(), any())).thenThrow(new RuntimeException("redis down"));

        assertThat(rateLimitService.tryAcquire("travel:rate:user:1")).isTrue();
    }

    @Test
    void tryAcquire_disabled_skipsRedis() {
        properties.setEnabled(false);

        assertThat(rateLimitService.tryAcquire("travel:rate:user:1")).isTrue();
        verifyNoInteractions(stringRedisTemplate);
    }

    @Test
    void tryAcquire_nonPositiveLimit_skipsRedis() {
        properties.setLimit(0);

        assertThat(rateLimitService.tryAcquire("travel:rate:user:1")).isTrue();
        verifyNoInteractions(stringRedisTemplate);
    }
}
