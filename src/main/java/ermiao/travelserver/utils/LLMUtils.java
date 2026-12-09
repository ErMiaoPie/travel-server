package ermiao.travelserver.utils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.*;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class LLMUtils {
    private final String apiKey;
    private final String baseUrl;
    private final String model;
    private final OkHttpClient client;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public LLMUtils(String apiKey, String baseUrl, String model) {
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
        this.model = model;
        this.client = new OkHttpClient.Builder()
                .connectTimeout(60, TimeUnit.SECONDS)
                .readTimeout(120, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .build();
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

    // 非流式调用
    public String chat(String sysPrompt, String userPrompt) {
        String requestBody = buildRequestBody(sysPrompt, userPrompt, false);
        Request request = new Request.Builder()
                .url(baseUrl + "/chat/completions")
                .addHeader("Content-Type", "application/json")
                .addHeader("Authorization", "Bearer " + apiKey)
                .post(RequestBody.create(requestBody, MediaType.parse("application/json; charset=utf-8")))
                .build();
        try (Response response = client.newCall(request).execute()) {
            String body = response.body() != null ? response.body().string() : "";
            if (!response.isSuccessful()) {
                throw new IOException("LLM调用异常 HTTP " + response.code() + "，响应: " + body);
            }
            return extractResponse(body);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * 流式调用。每收到一段内容就回调 callback；session 可用于外部取消（客户端断开、SSE 超时）。
     */
    public String chatStream(String sysPrompt, String userPrompt,
                             Consumer<String> callback, StreamSession session) throws IOException {
        String requestBody = buildRequestBody(sysPrompt, userPrompt, true);
        Request request = new Request.Builder()
                .url(baseUrl + "/chat/completions")
                .addHeader("Content-Type", "application/json")
                .addHeader("Accept", "text/event-stream")
                .addHeader("Authorization", "Bearer " + apiKey)
                .post(RequestBody.create(requestBody, MediaType.parse("application/json; charset=utf-8")))
                .build();

        Call call = client.newCall(request);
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
                    JsonNode delta = choices.get(0).path("delta");
                    JsonNode contentNode = delta.get("content");
                    // content 可能是 JSON null（首帧 / 思考阶段），不能直接 asText()，否则会得到字符串 "null"
                    if (contentNode != null && contentNode.isTextual()) {
                        String content = contentNode.asText();
                        if (!content.isEmpty()) {
                            answer.append(content);
                            if (callback != null) {
                                callback.accept(content);
                            }
                        }
                    }
                    // reasoning_content（思考过程）这里不转发，避免客户端长时间收不到任何数据由上层心跳保活
                }
            }
        } catch (IOException e) {
            if (session != null && session.isCancelled()) {
                throw new IOException("流式调用已取消", e);
            }
            throw e;
        } finally {
            if (session != null) {
                session.detach(call);
            }
        }
        return answer.toString();
    }

    public String buildRequestBody(String sysPrompt, String userPrompt, boolean stream) {
        StringBuilder stringBuilder = new StringBuilder();
        stringBuilder.append("{");
        stringBuilder.append("\"model\":\"" + model + "\",");
        stringBuilder.append("\"stream\":" + stream + ",");
        stringBuilder.append("\"messages\":[");
        if (sysPrompt != null && !sysPrompt.isEmpty()) {
            stringBuilder.append("{\"role\":\"system\",\"content\":\"" + escapeJson(sysPrompt) + "\"},");
        }
        stringBuilder.append("{\"role\":\"user\",\"content\":\"" + escapeJson(userPrompt) + "\"}");
        stringBuilder.append("],");
        stringBuilder.append("\"temperature\":0.5");
        stringBuilder.append("}");
        return stringBuilder.toString();
    }

    private String extractResponse(String response) throws IOException {
        JsonNode rootNode = objectMapper.readTree(response);
        JsonNode choices = rootNode.get("choices");
        if (choices != null && choices.isArray() && !choices.isEmpty()) {
            // Markdown 清洗要作用在模型返回的 content 上，而不是整个 API 响应外壳上
            String content = choices.get(0).path("message").path("content").asText();
            return content.replace("```json", "").replace("```", "").trim();
        }
        return "";
    }

    public static String escapeJson(String input) {
        if (input == null) {
            return "";
        }

        return input
                // 1. 必须先转义反斜杠，防止后续添加的转义符被二次转义
                .replace("\\", "\\\\")
                // 2. 转义双引号
                .replace("\"", "\\\"")
                // 3. 转义换行符 (LF)
                .replace("\n", "\\n")
                // 4. 转义回车符 (CR)
                .replace("\r", "\\r")
                // 5. 转义制表符 (Tab)
                .replace("\t", "\\t");
    }

    public String buildTravelPrompt(String city, Double budget, Integer days) {
        return "你是一个专业的旅游规划师，擅长根据用户的需求生成详细的旅行行程。\n\n" +
                "请根据以下信息为用户生成一份详细的旅游规划：\n" +
                "- 目的地城市：" + city + "\n" +
                "- 预算：" + budget + " 元\n" +
                "- 旅行天数：" + days + " 天\n\n" +
                "要求：\n" +
                "1. 每天的行程安排（上午、下午、晚上）\n" +
                "2. 每个景点的详细介绍\n" +
                "3. 交通建议\n" +
                "4. 预算分配明细（住宿、餐饮、交通、门票、其他，各项总和需尽量贴近总预算）\n" +
                "5. 注意事项和避坑警告\n\n" +
                "请严格以 JSON 格式输出，不要输出任何 Markdown 标记（如 ```json ），不要包含任何额外的解释文字。\n" +
                "输出的 JSON 结构必须完全符合以下示例（请根据实际天数填充 dailyItinerary 数组，date 字段可以基于当前日期推算或使用占位符）：\n" +
                "{\n" +
                "  \"city\": \"" + city + "\",\n" +
                "  \"days\": " + days + ",\n" +
                "  \"totalBudget\": " + budget + ",\n" +
                "  \"dailyItinerary\": [\n" +
                "    {\n" +
                "      \"day\": 1,\n" +
                "      \"date\": \"2024-05-01\",\n" +
                "      \"morning\": {\n" +
                "        \"spot\": \"景点名称\",\n" +
                "        \"duration\": \"游玩时长\",\n" +
                "        \"transportation\": \"交通建议\",\n" +
                "        \"description\": \"详细介绍\",\n" +
                "        \"ticket\": \"门票信息\"\n" +
                "      },\n" +
                "      \"afternoon\": {\n" +
                "        \"spot\": \"景点名称\",\n" +
                "        \"duration\": \"游玩时长\",\n" +
                "        \"transportation\": \"交通建议\",\n" +
                "        \"description\": \"详细介绍\",\n" +
                "        \"ticket\": \"门票信息\"\n" +
                "      },\n" +
                "      \"evening\": {\n" +
                "        \"spot\": \"景点名称\",\n" +
                "        \"duration\": \"游玩时长\",\n" +
                "        \"transportation\": \"交通建议\",\n" +
                "        \"description\": \"详细介绍\",\n" +
                "        \"ticket\": \"门票信息\"\n" +
                "      }\n" +
                "    }\n" +
                "  ],\n" +
                "  \"budgetBreakdown\": {\n" +
                "    \"accommodation\": 0.0,\n" +
                "    \"food\": 0.0,\n" +
                "    \"transportation\": 0.0,\n" +
                "    \"tickets\": 0.0,\n" +
                "    \"other\": 0.0\n" +
                "  },\n" +
                "  \"tips\": [\"提示1\", \"提示2\"],\n" +
                "  \"warnings\": [\"警告1\", \"警告2\"]\n" +
                "}";
    }
}
