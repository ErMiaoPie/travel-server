package ermiao.travelserver.client;

/**
 * 传给 LLM 的单条对话消息，role 使用协议要求的 system / user / assistant。
 */
public record LlmMessage(String role, String content) {
}
