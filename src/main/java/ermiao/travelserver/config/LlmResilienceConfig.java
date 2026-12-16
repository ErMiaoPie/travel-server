package ermiao.travelserver.config;

import ermiao.travelserver.client.LlmClient;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;

/**
 * LLM 调用防护（Resilience4j）。
 * <p>
 * 重试仅作用于非流式调用（流式重试会重复输出），熔断同时作用于流式与非流式调用。
 * 超时由 OkHttp 的 connect/read/write timeout 与 SSE stream-timeout 控制。
 */
@Configuration
public class LlmResilienceConfig {

    private static final Logger log = LoggerFactory.getLogger(LlmResilienceConfig.class);

    @Bean
    public CircuitBreaker llmCircuitBreaker(LlmProperties properties) {
        LlmProperties.CircuitBreakerSettings settings = properties.getCircuitBreaker();
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(settings.getSlidingWindowSize())
                .minimumNumberOfCalls(settings.getMinimumNumberOfCalls())
                .failureRateThreshold(settings.getFailureRateThreshold())
                .waitDurationInOpenState(settings.getWaitDurationInOpenState())
                .permittedNumberOfCallsInHalfOpenState(settings.getPermittedNumberOfCallsInHalfOpenState())
                .automaticTransitionFromOpenToHalfOpenEnabled(true)
                // 客户端主动断开 / SSE 超时导致的取消不算上游失败，避免误触发熔断
                .ignoreExceptions(LlmClient.StreamCancelledException.class)
                .build();
        CircuitBreaker circuitBreaker = CircuitBreaker.of("llm", config);
        circuitBreaker.getEventPublisher().onStateTransition(event ->
                log.warn("LLM 熔断器状态变更: {}", event.getStateTransition()));
        return circuitBreaker;
    }

    @Bean
    public Retry llmRetry(LlmProperties properties) {
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(Math.max(1, properties.getMaxRetries() + 1))
                .waitDuration(properties.getRetryWaitDuration())
                // 只对网络 IO 异常重试；HTTP 4xx/5xx、熔断拒绝等直接失败
                .retryExceptions(IOException.class)
                .build();
        Retry retry = Retry.of("llm", config);
        retry.getEventPublisher().onRetry(event ->
                log.warn("LLM 调用失败（第 {} 次重试）: {}",
                        event.getNumberOfRetryAttempts(), event.getLastThrowable().getMessage()));
        return retry;
    }
}
