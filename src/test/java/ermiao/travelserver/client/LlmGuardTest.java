package ermiao.travelserver.client;

import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.common.LlmScene;
import ermiao.travelserver.config.LlmProperties;
import ermiao.travelserver.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LlmGuardTest {

    private LlmProperties properties;
    private LlmGuard llmGuard;

    @BeforeEach
    void setUp() {
        properties = new LlmProperties();
        properties.setMaxInputChars(100);
        properties.setAllowedScenes(EnumSet.of(LlmScene.CHAT));
        llmGuard = new LlmGuard(properties);
    }

    @Test
    void checkScene_allowedScenePasses() {
        assertThatCode(() -> llmGuard.checkScene(LlmScene.CHAT)).doesNotThrowAnyException();
    }

    @Test
    void checkScene_disallowedSceneThrows() {
        assertThatThrownBy(() -> llmGuard.checkScene(LlmScene.RECOMMEND))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.LLM_SCENE_NOT_ALLOWED);
    }

    @Test
    void checkScene_nullAllowedScenesThrows() {
        properties.setAllowedScenes(null);

        assertThatThrownBy(() -> llmGuard.checkScene(LlmScene.CHAT))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.LLM_SCENE_NOT_ALLOWED);
    }

    @Test
    void checkInputLength_withinLimitPasses() {
        assertThatCode(() -> llmGuard.checkInputLength(100)).doesNotThrowAnyException();
    }

    @Test
    void checkInputLength_overLimitThrows() {
        assertThatThrownBy(() -> llmGuard.checkInputLength(101))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INPUT_TOO_LONG);
    }

    @Test
    void checkInputLength_nonPositiveLimitDisablesCheck() {
        properties.setMaxInputChars(0);

        assertThatCode(() -> llmGuard.checkInputLength(100000)).doesNotThrowAnyException();
    }
}
