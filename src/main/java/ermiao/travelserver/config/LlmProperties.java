package ermiao.travelserver.config;

import ermiao.travelserver.common.LlmScene;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.EnumSet;
import java.util.Set;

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
    private int maxRetries = 2;

    /** 非流式重试的等待时间。 */
    private Duration retryWaitDuration = Duration.ofMillis(500);

    /** 每用户每日可调用 LLM 的总次数（各场景共用），<= 0 表示不限制。 */
    private int dailyQuota = 3;

    /** 单次 LLM 请求输入字符上限（系统提示词 + 上下文消息），<= 0 表示不限制。 */
    private int maxInputChars = 4000;

    /** 允许调用 LLM 的业务场景白名单。 */
    private Set<LlmScene> allowedScenes = EnumSet.allOf(LlmScene.class);

    /** 熔断器配置。 */
    private CircuitBreakerSettings circuitBreaker = new CircuitBreakerSettings();

    @Getter
    @Setter
    public static class CircuitBreakerSettings {

        /** 滑动窗口大小（按调用次数统计）。 */
        private int slidingWindowSize = 10;

        /** 窗口内最少调用次数，达到后才开始计算失败率。 */
        private int minimumNumberOfCalls = 5;

        /** 失败率阈值（百分比）。 */
        private float failureRateThreshold = 50;

        /** 熔断打开后保持多久再进入半开状态。 */
        private Duration waitDurationInOpenState = Duration.ofSeconds(30);

        /** 半开状态下允许的试探调用次数。 */
        private int permittedNumberOfCallsInHalfOpenState = 2;
    }
}
