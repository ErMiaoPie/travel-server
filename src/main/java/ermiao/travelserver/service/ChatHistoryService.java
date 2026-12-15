package ermiao.travelserver.service;

import ermiao.travelserver.entity.ChatMessage;
import ermiao.travelserver.response.ChatMessageResponse;
import ermiao.travelserver.response.ChatSessionResponse;
import ermiao.travelserver.response.PageResponse;

import java.util.List;

/**
 * 对话历史业务接口：会话与消息的持久化、查询和删除。
 */
public interface ChatHistoryService {

    /**
     * 本次对话所需上下文：会话 ID + 按时间正序排列的最近若干条消息（包含刚保存的用户消息）。
     */
    record ChatContext(Long conversationId, List<ChatMessage> messages) {
    }

    /**
     * 解析或创建会话，保存用户消息，并返回用于调用 LLM 的最近上下文。
     * <p>
     * conversationId 为 null 时新建会话（标题取首条消息摘要）；不为 null 时必须属于当前用户。
     */
    ChatContext prepareChat(Long userId, Long conversationId, String message);

    /**
     * 保存助手完整回复；流被中断时调用方不会调用它。
     */
    void saveAssistantMessage(Long conversationId, String content);

    /**
     * 分页查询当前用户的会话，按最近活跃时间倒序。
     */
    PageResponse<ChatSessionResponse> pageSessions(Long userId, long page, long size);

    /**
     * 查询指定会话的历史消息（按消息 ID 正序），仅限会话所有者。
     */
    List<ChatMessageResponse> listMessages(Long userId, Long conversationId);

    /**
     * 逻辑删除会话，仅限会话所有者。
     */
    void deleteSession(Long userId, Long conversationId);
}
