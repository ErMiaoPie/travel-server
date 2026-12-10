package ermiao.travelserver.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 异步线程池配置。
 * <p>
 * SSE 任务生命周期长（一个连接对应一个任务），不能使用无上限的 cachedThreadPool，
 * 否则并发连接会把线程数无限推高。这里使用有界队列 + AbortPolicy 做背压，
 * 由调用方捕获拒绝异常并以 SSE error 事件结束请求。
 */
@Configuration
public class AsyncConfig {

    /** 流式对话线程池：核心 4、最大 8、队列 32，超过直接拒绝。 */
    @Bean
    public ThreadPoolTaskExecutor llmStreamExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(32);
        executor.setThreadNamePrefix("llm-stream-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        // 优雅关闭：等待在途 SSE 任务结束（最多 20s），而不是 shutdownNow 直接中断
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(20);
        return executor;
    }

    /** SSE 心跳调度线程池，单线程即可。 */
    @Bean
    public ThreadPoolTaskScheduler sseHeartbeatScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("sse-heartbeat-");
        // 心跳任务在每个 SSE 结束时都会 cancel，及时从延迟队列移除，避免堆积
        scheduler.setRemoveOnCancelPolicy(true);
        scheduler.setWaitForTasksToCompleteOnShutdown(false);
        scheduler.setAwaitTerminationSeconds(5);
        return scheduler;
    }
}
