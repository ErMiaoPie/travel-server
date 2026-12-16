package ermiao.travelserver.client;

import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.common.LlmScene;
import ermiao.travelserver.config.LlmProperties;
import ermiao.travelserver.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * LLM 调用前置防护：场景白名单与输入长度上限。
 */
@Component
@RequiredArgsConstructor
public class LlmGuard {

    private final LlmProperties llmProperties;

    public void checkScene(LlmScene scene) {
        Set<LlmScene> allowed = llmProperties.getAllowedScenes();
        if (allowed == null || !allowed.contains(scene)) {
            throw new BusinessException(ErrorCode.LLM_SCENE_NOT_ALLOWED);
        }
    }

    /**
     * @param chars 本次请求传给 LLM 的输入总字符数（含系统提示词与上下文）
     */
    public void checkInputLength(int chars) {
        int max = llmProperties.getMaxInputChars();
        if (max > 0 && chars > max) {
            throw new BusinessException(ErrorCode.INPUT_TOO_LONG);
        }
    }
}
