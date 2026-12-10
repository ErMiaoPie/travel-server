package ermiao.travelserver.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 提示词模板加载器：启动时从 classpath 读取并缓存，文件缺失会直接导致启动失败。
 * 模板路径可通过 {@code prompt.chat-system} / {@code prompt.travel-plan} 覆盖。
 */
@Component
public class PromptLoader {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{(city|budget|days)}}");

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

    /**
     * 生成行程接口的提示词模板，单次扫描替换城市/预算/天数占位符。
     * 单次替换可避免用户输入中恰好包含占位符时被二次替换。
     */
    public String travelPlanPrompt(String city, BigDecimal budget, Integer days) {
        Map<String, String> values = Map.of(
                "city", city == null ? "" : city,
                "budget", budget == null ? "" : budget.toPlainString(),
                "days", days == null ? "" : String.valueOf(days));
        Matcher matcher = PLACEHOLDER.matcher(travelPlanTemplate);
        StringBuilder prompt = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(prompt, Matcher.quoteReplacement(values.get(matcher.group(1))));
        }
        matcher.appendTail(prompt);
        return prompt.toString();
    }
}
