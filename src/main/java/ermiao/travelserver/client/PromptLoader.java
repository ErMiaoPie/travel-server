package ermiao.travelserver.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 提示词模板加载器：启动时从 classpath 读取并缓存，文件缺失会直接导致启动失败。
 * 模板路径可通过 {@code prompt.chat-system} / {@code prompt.travel-plan} 覆盖。
 */
@Component
public class PromptLoader {

    private static final String CITY_PLACEHOLDER = "{{city}}";
    private static final String BUDGET_PLACEHOLDER = "{{budget}}";
    private static final String DAYS_PLACEHOLDER = "{{days}}";

    private final String chatSystemPrompt;
    private final String travelPlanTemplate;

    public PromptLoader(
            @Value("${prompt.chat-system:classpath:prompts/chat-system.txt}") Resource chatSystemPromptResource,
            @Value("${prompt.travel-plan:classpath:prompts/travel-plan.txt}") Resource travelPlanResource)
            throws IOException {
        this.chatSystemPrompt = chatSystemPromptResource.getContentAsString(StandardCharsets.UTF_8).trim();
        this.travelPlanTemplate = travelPlanResource.getContentAsString(StandardCharsets.UTF_8).trim();
    }

    /** 对话接口的系统提示词。 */
    public String chatSystemPrompt() {
        return chatSystemPrompt;
    }

    /** 生成行程接口的提示词模板，替换城市/预算/天数占位符。 */
    public String travelPlanPrompt(String city, Double budget, Integer days) {
        return travelPlanTemplate
                .replace(CITY_PLACEHOLDER, city == null ? "" : city)
                .replace(BUDGET_PLACEHOLDER, budget == null ? "" : String.valueOf(budget))
                .replace(DAYS_PLACEHOLDER, days == null ? "" : String.valueOf(days));
    }
}
