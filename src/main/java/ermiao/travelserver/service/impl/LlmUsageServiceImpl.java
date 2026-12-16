package ermiao.travelserver.service.impl;

import ermiao.travelserver.common.LlmScene;
import ermiao.travelserver.config.LlmProperties;
import ermiao.travelserver.entity.LlmCallLog;
import ermiao.travelserver.mapper.LlmCallLogMapper;
import ermiao.travelserver.service.LlmUsageService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LlmUsageServiceImpl implements LlmUsageService {

    private static final Logger log = LoggerFactory.getLogger(LlmUsageServiceImpl.class);
    private static final int ERROR_MESSAGE_MAX_LENGTH = 500;

    private final LlmCallLogMapper llmCallLogMapper;
    private final LlmProperties llmProperties;

    @Override
    public void record(Long userId, LlmScene scene, int promptTokens, int completionTokens,
                       long durationMs, boolean success, String errorMessage) {
        try {
            LlmCallLog entry = new LlmCallLog();
            entry.setUserId(userId);
            entry.setScene(scene.name());
            entry.setModel(llmProperties.getModel());
            entry.setPromptTokens(promptTokens);
            entry.setCompletionTokens(completionTokens);
            entry.setDurationMs(durationMs);
            entry.setSuccess(success ? 1 : 0);
            entry.setErrorMessage(truncate(errorMessage));
            llmCallLogMapper.insert(entry);
        } catch (Exception e) {
            log.warn("记录 LLM 调用日志失败: userId={}, scene={}, reason={}", userId, scene, e.getMessage());
        }
    }

    private String truncate(String text) {
        if (text == null) {
            return null;
        }
        return text.length() <= ERROR_MESSAGE_MAX_LENGTH
                ? text
                : text.substring(0, ERROR_MESSAGE_MAX_LENGTH);
    }
}
