package ermiao.travelserver.common;

/**
 * LLM 调用场景。所有调用都要显式标明场景，并受 llm.allowed-scenes 白名单约束。
 */
public enum LlmScene {
    /** 结构化行程生成（非流式） */
    RECOMMEND,
    /** 多轮对话（SSE 流式） */
    CHAT
}
