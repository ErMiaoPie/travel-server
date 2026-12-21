package ermiao.travelserver.service.impl;

import ermiao.travelserver.common.LlmScene;
import ermiao.travelserver.config.LlmProperties;
import ermiao.travelserver.entity.LlmCallLog;
import ermiao.travelserver.mapper.LlmCallLogMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LlmUsageServiceImplTest {

    @Mock
    private LlmCallLogMapper llmCallLogMapper;

    private LlmUsageServiceImpl usageService;

    @BeforeEach
    void setUp() {
        LlmProperties properties = new LlmProperties();
        properties.setModel("deepseek-chat");
        usageService = new LlmUsageServiceImpl(llmCallLogMapper, properties);
    }

    @Test
    void record_success_shouldInsertLogEntry() {
        usageService.record(1L, LlmScene.RECOMMEND, 100, 50, 1234L, true, null);

        ArgumentCaptor<LlmCallLog> captor = ArgumentCaptor.forClass(LlmCallLog.class);
        verify(llmCallLogMapper).insert(captor.capture());
        LlmCallLog entry = captor.getValue();
        assertThat(entry.getUserId()).isEqualTo(1L);
        assertThat(entry.getScene()).isEqualTo("RECOMMEND");
        assertThat(entry.getModel()).isEqualTo("deepseek-chat");
        assertThat(entry.getPromptTokens()).isEqualTo(100);
        assertThat(entry.getCompletionTokens()).isEqualTo(50);
        assertThat(entry.getDurationMs()).isEqualTo(1234L);
        assertThat(entry.getSuccess()).isEqualTo(1);
        assertThat(entry.getErrorMessage()).isNull();
    }

    @Test
    void record_failure_shouldTruncateErrorMessage() {
        usageService.record(1L, LlmScene.CHAT, 10, 0, 50L, false, "x".repeat(600));

        ArgumentCaptor<LlmCallLog> captor = ArgumentCaptor.forClass(LlmCallLog.class);
        verify(llmCallLogMapper).insert(captor.capture());
        assertThat(captor.getValue().getSuccess()).isZero();
        assertThat(captor.getValue().getErrorMessage()).hasSize(500);
    }

    @Test
    void record_shortErrorMessage_shouldNotBeTruncated() {
        usageService.record(1L, LlmScene.CHAT, 10, 0, 50L, false, "cancelled");

        ArgumentCaptor<LlmCallLog> captor = ArgumentCaptor.forClass(LlmCallLog.class);
        verify(llmCallLogMapper).insert(captor.capture());
        assertThat(captor.getValue().getErrorMessage()).isEqualTo("cancelled");
    }

    @Test
    void record_mapperFailure_shouldBeSwallowed() {
        when(llmCallLogMapper.insert(any(LlmCallLog.class))).thenThrow(new RuntimeException("db down"));

        assertThatCode(() -> usageService.record(1L, LlmScene.CHAT, 10, 0, 50L, true, null))
                .doesNotThrowAnyException();
        verify(llmCallLogMapper).insert(any(LlmCallLog.class));
    }
}
