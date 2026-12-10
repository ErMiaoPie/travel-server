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

    /** 采样温度（0~2，越低越稳定）。 */
    private double temperature = 0.5;

    /** SSE 超时（毫秒），0 表示不超时。 */
    private long streamTimeoutMs = 0;

    /** SSE 心跳间隔（毫秒），<= 0 表示关闭心跳。 */
    private long heartbeatMs = 15000;

    /** HTTP 连接超时（毫秒）。 */
    private long connectTimeoutMs = 60000;

    /** HTTP 读取超时（毫秒）。 */
    private long readTimeoutMs = 120000;

    /** HTTP 写入超时（毫秒）。 */
    private long writeTimeoutMs = 60000;

    /** 非流式调用网络失败重试次数，0 表示不重试；流式调用不重试，避免重复输出。 */
    private int maxRetries = 0;
}
