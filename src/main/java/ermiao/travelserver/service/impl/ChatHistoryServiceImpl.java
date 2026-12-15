package ermiao.travelserver.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import ermiao.travelserver.common.ChatRole;
import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.common.TokenEstimator;
import ermiao.travelserver.entity.ChatMessage;
import ermiao.travelserver.entity.ChatSession;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.ChatMessageMapper;
import ermiao.travelserver.mapper.ChatSessionMapper;
import ermiao.travelserver.response.ChatMessageResponse;
import ermiao.travelserver.response.ChatSessionResponse;
import ermiao.travelserver.response.PageResponse;
import ermiao.travelserver.service.ChatHistoryService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ChatHistoryServiceImpl implements ChatHistoryService {

    private static final Logger log = LoggerFactory.getLogger(ChatHistoryServiceImpl.class);
    private static final long MAX_PAGE_SIZE = 50;
    private static final int MAX_CONTEXT_MESSAGES = 20;
    private static final int TITLE_MAX_LENGTH = 30;

    private final ChatSessionMapper sessionMapper;
    private final ChatMessageMapper messageMapper;

    @Override
    @Transactional
    public ChatContext prepareChat(Long userId, Long conversationId, String message) {
        String content = message.trim();
        ChatSession session = conversationId == null
                ? createSession(userId, content)
                : requireOwned(userId, conversationId);

        insertMessage(session.getId(), ChatRole.USER, content);
        List<ChatMessage> history = recentMessages(session.getId());
        return new ChatContext(session.getId(), history);
    }

    @Override
    @Transactional
    public void saveAssistantMessage(Long conversationId, String content) {
        if (content == null || content.isBlank()) {
            log.warn("助手回复为空，不落库: conversationId={}", conversationId);
            return;
        }
        insertMessage(conversationId, ChatRole.ASSISTANT, content);
    }

    @Override
    public PageResponse<ChatSessionResponse> pageSessions(Long userId, long page, long size) {
        if (page < 1 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(ErrorCode.PARAM_ERROR);
        }

        Page<ChatSession> result = sessionMapper.selectPage(
                Page.of(page, size),
                Wrappers.<ChatSession>lambdaQuery()
                        .eq(ChatSession::getUserId, userId)
                        .orderByDesc(ChatSession::getUpdatedAt)
                        .orderByDesc(ChatSession::getId));

        List<ChatSessionResponse> records = result.getRecords().stream()
                .map(ChatSessionResponse::from)
                .toList();
        return PageResponse.of(result.getCurrent(), result.getSize(), result.getTotal(), records);
    }

    @Override
    public List<ChatMessageResponse> listMessages(Long userId, Long conversationId) {
        requireOwned(userId, conversationId);
        return messageMapper.selectList(Wrappers.<ChatMessage>lambdaQuery()
                        .eq(ChatMessage::getSessionId, conversationId)
                        .orderByAsc(ChatMessage::getId))
                .stream()
                .map(ChatMessageResponse::from)
                .toList();
    }

    @Override
    public void deleteSession(Long userId, Long conversationId) {
        // 条件里必须同时带 user_id，避免通过主键删除他人会话
        int rows = sessionMapper.delete(Wrappers.<ChatSession>lambdaQuery()
                .eq(ChatSession::getId, conversationId)
                .eq(ChatSession::getUserId, userId));
        if (rows == 0) {
            throw new BusinessException(ErrorCode.SESSION_NOT_FOUND);
        }
        log.info("会话已删除: id={}, userId={}", conversationId, userId);
    }

    private ChatSession createSession(Long userId, String firstMessage) {
        String title = buildTitle(firstMessage);
        ChatSession session = new ChatSession();
        session.setUserId(userId);
        session.setTitle(title);
        session.setDeleted(0);
        sessionMapper.insert(session);
        log.info("会话已创建: id={}, userId={}", session.getId(), userId);
        return session;
    }

    private ChatSession requireOwned(Long userId, Long conversationId) {
        ChatSession session = sessionMapper.selectOne(Wrappers.<ChatSession>lambdaQuery()
                .eq(ChatSession::getId, conversationId)
                .eq(ChatSession::getUserId, userId));
        if (session == null) {
            // 不存在、已删除或非本人所有统一返回 404，避免泄露他人会话是否存在
            throw new BusinessException(ErrorCode.SESSION_NOT_FOUND);
        }
        return session;
    }

    private void insertMessage(Long sessionId, ChatRole role, String content) {
        ChatMessage message = new ChatMessage();
        message.setSessionId(sessionId);
        message.setRole(role.name());
        message.setContent(content);
        message.setTokenCount(TokenEstimator.estimate(content));
        messageMapper.insert(message);
        touchSession(sessionId);
    }

    /**
     * 插入消息不会触发 chat_session 的 ON UPDATE CURRENT_TIMESTAMP，需要显式刷新 updated_at，
     * 否则会话列表按最近活跃时间排序会不准确。
     */
    private void touchSession(Long sessionId) {
        ChatSession patch = new ChatSession();
        patch.setId(sessionId);
        patch.setUpdatedAt(LocalDateTime.now());
        sessionMapper.updateById(patch);
    }

    /**
     * 取最近 MAX_CONTEXT_MESSAGES 条消息（包含刚插入的当前用户消息），反转成正序供 LLM 使用。
     */
    private List<ChatMessage> recentMessages(Long sessionId) {
        List<ChatMessage> latest = messageMapper.selectList(Wrappers.<ChatMessage>lambdaQuery()
                .eq(ChatMessage::getSessionId, sessionId)
                .orderByDesc(ChatMessage::getId)
                .last("LIMIT " + MAX_CONTEXT_MESSAGES));
        List<ChatMessage> ordered = new ArrayList<>(latest);
        Collections.reverse(ordered);
        return ordered;
    }

    private String buildTitle(String message) {
        String singleLine = message.replaceAll("\\s+", " ").trim();
        if (singleLine.length() <= TITLE_MAX_LENGTH) {
            return singleLine;
        }
        return singleLine.substring(0, TITLE_MAX_LENGTH) + "…";
    }
}
