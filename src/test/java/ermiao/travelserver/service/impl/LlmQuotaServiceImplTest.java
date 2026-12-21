package ermiao.travelserver.service.impl;

import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.config.LlmProperties;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.LlmCallLogMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LlmQuotaServiceImplTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private LlmCallLogMapper llmCallLogMapper;

    private LlmProperties llmProperties;
    private LlmQuotaServiceImpl quotaService;

    @BeforeEach
    void setUp() {
        llmProperties = new LlmProperties();
        llmProperties.setDailyQuota(3);
        quotaService = new LlmQuotaServiceImpl(stringRedisTemplate, llmCallLogMapper, llmProperties);
    }

    @Test
    @SuppressWarnings("unchecked")
    void acquire_withinQuota_shouldPassAndUseDailyKey() {
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList(), any(), any()))
                .thenReturn(1L);

        assertThatCode(() -> quotaService.acquire(7L)).doesNotThrowAnyException();

        ArgumentCaptor<List<String>> keysCaptor = ArgumentCaptor.forClass(List.class);
        verify(stringRedisTemplate).execute(any(RedisScript.class), keysCaptor.capture(), any(), any());
        assertThat(keysCaptor.getValue()).singleElement()
                .asString()
                .matches("travel:llm:quota:7:\\d{8}");
        verifyNoInteractions(llmCallLogMapper);
    }

    @Test
    @SuppressWarnings("unchecked")
    void acquire_exceeded_shouldThrowQuotaExceeded() {
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList(), any(), any()))
                .thenReturn(-1L);

        assertThatThrownBy(() -> quotaService.acquire(7L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.QUOTA_EXCEEDED);
        verifyNoInteractions(llmCallLogMapper);
    }

    @Test
    @SuppressWarnings("unchecked")
    void acquire_nullScriptResult_shouldFallbackToDatabase() {
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList(), any(), any()))
                .thenReturn(null);
        when(llmCallLogMapper.selectCount(any())).thenReturn(2L);

        assertThatCode(() -> quotaService.acquire(7L)).doesNotThrowAnyException();
        verify(llmCallLogMapper).selectCount(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void acquire_redisError_shouldFallbackToDatabaseAndRejectWhenExhausted() {
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList(), any(), any()))
                .thenThrow(new RuntimeException("redis down"));
        when(llmCallLogMapper.selectCount(any())).thenReturn(3L);

        assertThatThrownBy(() -> quotaService.acquire(7L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.QUOTA_EXCEEDED);
    }

    @Test
    @SuppressWarnings("unchecked")
    void acquire_redisErrorAndDatabaseUnderLimit_shouldPass() {
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList(), any(), any()))
                .thenThrow(new RuntimeException("redis down"));
        when(llmCallLogMapper.selectCount(any())).thenReturn(1L);

        assertThatCode(() -> quotaService.acquire(7L)).doesNotThrowAnyException();
    }

    @Test
    void acquire_quotaDisabled_shouldSkipRedis() {
        llmProperties.setDailyQuota(0);

        quotaService.acquire(7L);

        verifyNoInteractions(stringRedisTemplate, llmCallLogMapper);
    }

    @Test
    void release_shouldExecuteLuaScript() {
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList())).thenReturn(1L);

        quotaService.release(7L);

        verify(stringRedisTemplate).execute(any(RedisScript.class), anyList());
    }

    @Test
    void release_redisError_shouldBeSwallowed() {
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList()))
                .thenThrow(new RuntimeException("redis down"));

        assertThatCode(() -> quotaService.release(7L)).doesNotThrowAnyException();
    }

    @Test
    void release_quotaDisabled_shouldSkipRedis() {
        llmProperties.setDailyQuota(-1);

        quotaService.release(7L);

        verify(stringRedisTemplate, never()).execute(any(RedisScript.class), anyList());
    }
}
