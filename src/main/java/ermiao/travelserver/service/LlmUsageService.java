package ermiao.travelserver.service;

import ermiao.travelserver.common.LlmScene;

/**
 * LLM 调用日志（llm_call_log）记录。
 */
public interface LlmUsageService {

    /**
     * 记录一次 LLM 调用。日志写入失败只告警，不影响主流程。
     *
     * @param durationMs 调用耗时（毫秒）
     * @param success    是否成功
     * @param errorMessage 失败原因，成功时传 null
     */
    void record(Long userId, LlmScene scene, int promptTokens, int completionTokens,
                long durationMs, boolean success, String errorMessage);
}
