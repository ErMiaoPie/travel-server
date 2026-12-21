package ermiao.travelserver.client;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class PromptLoaderTest {

    private static PromptLoader loader(String chatPrompt, String travelTemplate) throws Exception {
        return new PromptLoader(
                new ByteArrayResource(chatPrompt.getBytes(StandardCharsets.UTF_8)),
                new ByteArrayResource(travelTemplate.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void chatSystemPrompt_shouldBeTrimmed() throws Exception {
        PromptLoader loader = loader("  你是旅行助手  \n", "tpl");

        assertThat(loader.chatSystemPrompt()).isEqualTo("你是旅行助手");
    }

    @Test
    void travelPlanPrompt_shouldReplaceAllPlaceholders() throws Exception {
        PromptLoader loader = loader("sys", "城市={{city}}，预算={{budget}}，天数={{days}}");

        String prompt = loader.travelPlanPrompt("杭州", new BigDecimal("3000.50"), 3);

        assertThat(prompt).isEqualTo("城市=杭州，预算=3000.50，天数=3");
    }

    @Test
    void travelPlanPrompt_shouldNotReExpandUserInputContainingPlaceholders() throws Exception {
        PromptLoader loader = loader("sys", "城市={{city}}，天数={{days}}");

        String prompt = loader.travelPlanPrompt("{{days}}", BigDecimal.TEN, 2);

        assertThat(prompt).isEqualTo("城市={{days}}，天数=2");
    }

    @Test
    void travelPlanPrompt_nullValues_shouldBeReplacedWithEmptyString() throws Exception {
        PromptLoader loader = loader("sys", "城市={{city}}，预算={{budget}}，天数={{days}}");

        String prompt = loader.travelPlanPrompt(null, null, null);

        assertThat(prompt).isEqualTo("城市=，预算=，天数=");
    }
}
