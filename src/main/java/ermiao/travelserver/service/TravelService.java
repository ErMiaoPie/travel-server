package ermiao.travelserver.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import ermiao.travelserver.client.LlmClient;
import ermiao.travelserver.client.PromptLoader;
import ermiao.travelserver.config.LlmProperties;
import ermiao.travelserver.response.StreamChunk;
import ermiao.travelserver.response.StreamDone;
import ermiao.travelserver.response.StreamError;
import ermiao.travelserver.response.TravelRecommend;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class TravelService {

    private static final Logger log = LoggerFactory.getLogger(TravelService.class);

    private final LlmProperties llmProperties;
    private final LlmClient llmClient;
    private final PromptLoader promptLoader;
    private final ObjectMapper objectMapper;

    private final ExecutorService streamExecutor = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "llm-stream");
        t.setDaemon(true);
        return t;
    });

    private final ScheduledExecutorService heartbeatExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "sse-heartbeat");
        t.setDaemon(true);
        return t;
    });

    @PreDestroy
    public void destroy() {
        streamExecutor.shutdownNow();
        heartbeatExecutor.shutdownNow();
    }

    public TravelRecommend recommend(String city, Integer days, Double budget) {
        TravelRecommend result = new TravelRecommend();
        String prompt = promptLoader.travelPlanPrompt(city, budget, days);
        try {
            String response = llmClient.chat(null, prompt);
            return parseResponse(response);
        } catch (Exception e) {
            result.setSuccess(false);
            result.setError("旅游推荐失败");
            result.setResponse(e.getMessage());
            return result;
        }
    }

    public SseEmitter chat(String message) {
        SseEmitter emitter = new SseEmitter(llmProperties.getStreamTimeoutMs());
        LlmClient.StreamSession session = new LlmClient.StreamSession();

        // SSE 超时时取消上游 LLM 调用，避免客户端已断开而模型继续空跑
        emitter.onTimeout(() -> {
            log.warn("SSE 超时（{}ms），取消上游 LLM 调用", llmProperties.getStreamTimeoutMs());
            session.cancel();
            emitter.complete();
        });
        emitter.onError(ex -> session.cancel());
        emitter.onCompletion(session::cancel);

        streamExecutor.execute(() -> {
            ScheduledFuture<?> heartbeat = startHeartbeat(emitter, session);
            try {
                String sysPrompt = promptLoader.chatSystemPrompt();
                llmClient.chatStream(sysPrompt, message,
                        content -> sendData(emitter, new StreamChunk().of(content), session),
                        session);

                sendData(emitter, new StreamDone().of(), session);
                emitter.complete();
            } catch (Exception e) {
                if (session.isCancelled()) {
                    // 客户端已断开或 SSE 已超时：上游调用已取消，不要继续往关闭的响应写数据
                    log.info("SSE 连接已结束，停止流式输出: {}", e.getMessage());
                    return;
                }
                log.error("流式调用失败", e);
                try {
                    sendData(emitter, new StreamError().of(e.getMessage()), session);
                } catch (Exception sendEx) {
                    log.warn("发送错误事件失败: {}", sendEx.getMessage());
                }
                emitter.complete();
            } finally {
                if (heartbeat != null) {
                    heartbeat.cancel(false);
                }
            }
        });
        return emitter;
    }

    private ScheduledFuture<?> startHeartbeat(SseEmitter emitter, LlmClient.StreamSession session) {
        long heartbeatMs = llmProperties.getHeartbeatMs();
        if (heartbeatMs <= 0) {
            return null;
        }
        return heartbeatExecutor.scheduleAtFixedRate(() -> {
            if (session.isCancelled()) {
                return;
            }
            try {
                emitter.send(SseEmitter.event().comment("keep-alive"));
            } catch (Exception e) {
                log.debug("SSE 心跳发送失败，客户端可能已断开: {}", e.getMessage());
                session.cancel();
            }
        }, heartbeatMs, heartbeatMs, TimeUnit.MILLISECONDS);
    }

    private void sendData(SseEmitter emitter, Object payload, LlmClient.StreamSession session) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            emitter.send(SseEmitter.event().data(json));
        } catch (Exception e) {
            // 写失败通常意味着客户端已断开 / SSE 已结束，取消上游调用
            session.cancel();
            throw new RuntimeException("SSE 发送失败: " + e.getMessage(), e);
        }
    }

    private TravelRecommend parseResponse(String response) {
        TravelRecommend result = new TravelRecommend();
        try {
            if (response != null) {
                result = objectMapper.readValue(response, TravelRecommend.class);
            } else {
                result.setSuccess(false);
                result.setError("未能从响应中提取JSON");
                result.setResponse(response);
            }
        } catch (Exception e) {
            result.setSuccess(false);
            result.setError("解析JSON失败");
            result.setResponse(response);
        }
        return result;
    }
}
