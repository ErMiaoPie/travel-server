package ermiao.travelserver.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ermiao.travelserver.config.LlmProperties;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import okhttp3.Call;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/**
 * DeepSeek（OpenAI 兼容协议）客户端。
 * <p>
 * 相比原 {@code LLMUtils}：改为 Spring Bean，注入 OkHttpClient / ObjectMapper，
 * 超时与重试参数由 {@link LlmProperties} 提供，请求体统一用 Jackson 构建。
 */
@Component
public class LlmClient {

    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);
    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final LlmProperties properties;
    private final CircuitBreaker circuitBreaker;
    private final Retry retry;

    public LlmClient(OkHttpClient httpClient, ObjectMapper objectMapper, LlmProperties properties,
                     CircuitBreaker circuitBreaker, Retry retry) {
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.circuitBreaker = circuitBreaker;
        this.retry = retry;
    }

    /**
     * 客户端主动取消 / SSE 超时导致的流式调用中断。熔断器会忽略该异常，不计为上游失败。
     */
    public static class StreamCancelledException extends IOException {
        public StreamCancelledException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /**
     * 流式调用的会话句柄：外部（如 SSE 超时、客户端断开）可以通过 cancel() 中断正在进行的流式请求。
     */
    public static class StreamSession {
        private volatile Call call;
        private volatile boolean cancelled;

        void attach(Call call) {
            this.call = call;
            // 如果 attach 之前就已经被取消，立即取消该次调用
            if (cancelled) {
                call.cancel();
            }
        }

        void detach(Call call) {
            if (this.call == call) {
                this.call = null;
            }
        }

        public void cancel() {
            cancelled = true;
            Call current = this.call;
            if (current != null) {
                current.cancel();
            }
        }

        public boolean isCancelled() {
            return cancelled;
        }
    }

    /**
     * 非流式调用。仅对网络异常按 {@code llm.max-retries} 重试；HTTP 4xx/5xx 不重试。
     */
    public String chat(String sysPrompt, String userPrompt) {
        return chat(sysPrompt, List.of(new LlmMessage("user", userPrompt == null ? "" : userPrompt)));
    }

    /**
     * 非流式多轮调用：messages 按时间正序排列，已包含本轮用户消息。
     * <p>
     * 由 Resilience4j 的 Retry + CircuitBreaker 包裹：网络异常按配置重试，上游连续失败时熔断快速失败。
     */
    public String chat(String sysPrompt, List<LlmMessage> messages) {
        Request request = buildRequest(sysPrompt, messages, false);
        // 熔断器包在重试外层：一次用户请求的多次重试只计为一次熔断统计
        Callable<String> decorated = CircuitBreaker.decorateCallable(circuitBreaker,
                Retry.decorateCallable(retry, () -> executeChat(request)));
        try {
            return decorated.call();
        } catch (CallNotPermittedException e) {
            log.warn("LLM 熔断器处于打开状态，快速失败");
            throw new RuntimeException("AI 服务熔断中，请稍后重试", e);
        } catch (Exception e) {
            log.error("LLM 调用失败: {}", e.getMessage());
            throw new RuntimeException("LLM 调用失败", e);
        }
    }

    private String executeChat(Request request) throws IOException {
        try (Response response = httpClient.newCall(request).execute()) {
            String body = response.body() != null ? response.body().string() : "";
            if (!response.isSuccessful()) {
                throw new IllegalStateException("LLM调用异常 HTTP " + response.code() + "，响应: " + body);
            }
            return extractResponse(body);
        }
    }

    /**
     * 流式调用（单轮）。每收到一段内容就回调 onChunk；session 可用于外部取消（客户端断开、SSE 超时）。
     * 流式请求不做自动重试，避免已经输出的内容重复。
     */
    public String chatStream(String sysPrompt, String userPrompt,
                             Consumer<String> onChunk, StreamSession session) throws IOException {
        return chatStream(sysPrompt,
                List.of(new LlmMessage("user", userPrompt == null ? "" : userPrompt)),
                onChunk, session);
    }

    /**
     * 流式多轮调用：messages 按时间正序排列，已包含本轮用户消息。
     * 返回模型完整回复文本（供调用方落库），同时每段增量内容通过 onChunk 实时回调。
     * <p>
     * 流式请求不做自动重试，避免已经输出的内容重复；仍受熔断器保护。
     */
    public String chatStream(String sysPrompt, List<LlmMessage> messages,
                             Consumer<String> onChunk, StreamSession session) throws IOException {
        Request request = buildRequest(sysPrompt, messages, true);
        Callable<String> decorated = CircuitBreaker.decorateCallable(circuitBreaker,
                () -> doChatStream(request, onChunk, session));
        try {
            return decorated.call();
        } catch (IOException e) {
            throw e;
        } catch (CallNotPermittedException e) {
            log.warn("LLM 熔断器处于打开状态，拒绝流式调用");
            throw new IOException("AI 服务熔断中，请稍后重试", e);
        } catch (Exception e) {
            throw new IOException("LLM 流式调用失败", e);
        }
    }

    private String doChatStream(Request request, Consumer<String> onChunk, StreamSession session)
            throws IOException {
        Call call = httpClient.newCall(request);
        if (session != null) {
            session.attach(call);
        }

        StringBuilder answer = new StringBuilder();
        try (Response response = call.execute()) {
            if (!response.isSuccessful()) {
                String body = response.body() != null ? response.body().string() : "";
                throw new IOException("LLM调用异常 HTTP " + response.code() + "，响应: " + body);
            }
            if (response.body() == null) {
                throw new IOException("LLM流式响应体为空");
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(response.body().byteStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    // 只处理 data 行，忽略空行和注释行（如 ": keep-alive"）
                    if (!line.startsWith("data:")) {
                        continue;
                    }
                    String data = line.substring(5).trim();
                    if (data.isEmpty()) {
                        continue;
                    }
                    if ("[DONE]".equals(data)) {
                        break;
                    }
                    JsonNode node = objectMapper.readTree(data);
                    if (node.has("error")) {
                        throw new IOException("LLM流式返回错误: " + node.get("error"));
                    }
                    JsonNode choices = node.get("choices");
                    if (choices == null || !choices.isArray() || choices.isEmpty()) {
                        continue;
                    }
                    JsonNode contentNode = choices.get(0).path("delta").get("content");
                    // content 可能是 JSON null（首帧 / 思考阶段），不能直接 asText()，否则会得到字符串 "null"
                    if (contentNode != null && contentNode.isTextual()) {
                        String content = contentNode.asText();
                        if (!content.isEmpty()) {
                            answer.append(content);
                            if (onChunk != null) {
                                onChunk.accept(content);
                            }
                        }
                    }
                    // reasoning_content（思考过程）这里不转发，避免客户端长时间收不到任何数据由上层心跳保活
                }
            }
        } catch (IOException e) {
            if (session != null && session.isCancelled()) {
                throw new StreamCancelledException("流式调用已取消", e);
            }
            throw e;
        } finally {
            if (session != null) {
                session.detach(call);
            }
        }
        return answer.toString();
    }

    private Request buildRequest(String sysPrompt, List<LlmMessage> messages, boolean stream) {
        String payload = buildRequestBody(sysPrompt, messages, stream);
        Request.Builder builder = new Request.Builder()
                .url(properties.getBaseUrl() + "/chat/completions")
                .addHeader("Content-Type", "application/json")
                .addHeader("Authorization", "Bearer " + properties.getApiKey())
                .post(RequestBody.create(payload, JSON));
        if (stream) {
            builder.addHeader("Accept", "text/event-stream");
        }
        return builder.build();
    }

    /**
     * 用 Jackson 构建请求体，替代原手写 JSON 字符串拼接和 escapeJson。
     */
    private String buildRequestBody(String sysPrompt, List<LlmMessage> history, boolean stream) {
        List<Map<String, String>> messages = new ArrayList<>();
        if (sysPrompt != null && !sysPrompt.isEmpty()) {
            messages.add(message("system", sysPrompt));
        }
        if (history != null) {
            for (LlmMessage item : history) {
                if (item == null || item.content() == null || item.content().isEmpty()) {
                    continue;
                }
                String role = item.role() == null ? "user" : item.role();
                messages.add(message(role, item.content()));
            }
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", properties.getModel());
        payload.put("stream", stream);
        payload.put("messages", messages);
        payload.put("temperature", properties.getTemperature());

        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("构建 LLM 请求体失败", e);
        }
    }

    private Map<String, String> message(String role, String content) {
        Map<String, String> message = new LinkedHashMap<>();
        message.put("role", role);
        message.put("content", content);
        return message;
    }

    private String extractResponse(String response) throws IOException {
        JsonNode choices = objectMapper.readTree(response).get("choices");
        if (choices != null && choices.isArray() && !choices.isEmpty()) {
            // Markdown 清洗要作用在模型返回的 content 上，而不是整个 API 响应外壳上
            String content = choices.get(0).path("message").path("content").asText();
            return content.replace("```json", "").replace("```", "").trim();
        }
        return "";
    }
}
