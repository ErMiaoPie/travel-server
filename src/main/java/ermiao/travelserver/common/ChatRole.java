package ermiao.travelserver.common;

/**
 * 对话消息角色。数据库存大写字符串，调用 LLM 时转换为协议要求的 user / assistant。
 */
public enum ChatRole {
    USER,
    ASSISTANT,
    SYSTEM
}
