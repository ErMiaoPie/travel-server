package ermiao.travelserver.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * LLM 调用配置，对应 application.yaml 中的 {@code llm.*}。
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "llm")
public class LlmProperties {

    private String baseUrl;
    private String model;
    private String apiKey;

    /** SSE 超时（毫秒），0 表示不超时。 */
    private long streamTimeoutMs = 0;

    /** SSE 心跳间隔（毫秒），<= 0 表示关闭心跳。 */
    private long heartbeatMs = 15000;
}
