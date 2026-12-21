package ermiao.travelserver.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import ermiao.travelserver.common.ChatRole;
import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.entity.ChatMessage;
import ermiao.travelserver.entity.ChatSession;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.ChatMessageMapper;
import ermiao.travelserver.mapper.ChatSessionMapper;
import ermiao.travelserver.response.ChatMessageResponse;
import ermiao.travelserver.response.ChatSessionResponse;
import ermiao.travelserver.response.PageResponse;
import ermiao.travelserver.service.ChatHistoryService;
import ermiao.travelserver.support.MybatisPlusTestSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatHistoryServiceImplTest {

    @Mock
    private ChatSessionMapper sessionMapper;
    @Mock
    private ChatMessageMapper messageMapper;

    private ChatHistoryServiceImpl chatHistoryService;

    @BeforeAll
    static void initTableInfo() {
        MybatisPlusTestSupport.initTableInfo(ChatSession.class, ChatMessage.class);
    }

    @BeforeEach
    void setUp() {
        chatHistoryService = new ChatHistoryServiceImpl(sessionMapper, messageMapper);
    }

    @Test
    void prepareChat_newSession_shouldCreateSessionInsertMessageAndReverseHistory() {
        when(sessionMapper.insert(any(ChatSession.class))).thenAnswer(invocation -> {
            ChatSession session = invocation.getArgument(0);
            session.setId(10L);
            return 1;
        });
        ChatMessage newer = message(2L, 10L, "USER", "第二个问题");
        ChatMessage older = message(1L, 10L, "USER", "第一个问题");
        when(messageMapper.selectList(any())).thenReturn(List.of(newer, older));

        ChatHistoryService.ChatContext context = chatHistoryService.prepareChat(1L, null, "  第二个问题 ");

        assertThat(context.conversationId()).isEqualTo(10L);
        assertThat(context.messages()).extracting(ChatMessage::getId).containsExactly(1L, 2L);

        ArgumentCaptor<ChatSession> sessionCaptor = ArgumentCaptor.forClass(ChatSession.class);
        verify(sessionMapper).insert(sessionCaptor.capture());
        assertThat(sessionCaptor.getValue().getUserId()).isEqualTo(1L);
        assertThat(sessionCaptor.getValue().getTitle()).isEqualTo("第二个问题");
        assertThat(sessionCaptor.getValue().getDeleted()).isZero();

        ArgumentCaptor<ChatMessage> messageCaptor = ArgumentCaptor.forClass(ChatMessage.class);
        verify(messageMapper).insert(messageCaptor.capture());
        assertThat(messageCaptor.getValue().getSessionId()).isEqualTo(10L);
        assertThat(messageCaptor.getValue().getRole()).isEqualTo(ChatRole.USER.name());
        assertThat(messageCaptor.getValue().getContent()).isEqualTo("第二个问题");
        assertThat(messageCaptor.getValue().getTokenCount()).isPositive();
        verify(sessionMapper).updateById(any(ChatSession.class));
    }

    @Test
    void prepareChat_longFirstMessage_shouldTruncateTitleAndCollapseWhitespace() {
        when(sessionMapper.insert(any(ChatSession.class))).thenAnswer(invocation -> {
            ChatSession session = invocation.getArgument(0);
            session.setId(10L);
            return 1;
        });
        when(messageMapper.selectList(any())).thenReturn(List.of());
        String longMessage = "帮我  规划一个\n杭州三日游，要求包含西湖、灵隐寺、宋城和美食推荐，预算三千元以内";

        chatHistoryService.prepareChat(1L, null, longMessage);

        ArgumentCaptor<ChatSession> captor = ArgumentCaptor.forClass(ChatSession.class);
        verify(sessionMapper).insert(captor.capture());
        String title = captor.getValue().getTitle();
        assertThat(title).endsWith("…");
        assertThat(title).hasSize(31);
        assertThat(title).doesNotContain("\n").doesNotContain("  ");
    }

    @Test
    void prepareChat_existingOwnedSession_shouldAppendMessage() {
        ChatSession session = session(8L, 1L);
        when(sessionMapper.selectOne(any())).thenReturn(session);
        when(messageMapper.selectList(any())).thenReturn(List.of());

        ChatHistoryService.ChatContext context = chatHistoryService.prepareChat(1L, 8L, "继续");

        assertThat(context.conversationId()).isEqualTo(8L);
        verify(sessionMapper, never()).insert(any(ChatSession.class));
        verify(messageMapper).insert(any(ChatMessage.class));
    }

    @Test
    void prepareChat_existingNotOwned_shouldThrowSessionNotFound() {
        when(sessionMapper.selectOne(any())).thenReturn(null);

        assertThatThrownBy(() -> chatHistoryService.prepareChat(1L, 8L, "继续"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.SESSION_NOT_FOUND);
        verify(messageMapper, never()).insert(any(ChatMessage.class));
    }

    @Test
    void saveAssistantMessage_blank_shouldSkipInsert() {
        chatHistoryService.saveAssistantMessage(8L, null);
        chatHistoryService.saveAssistantMessage(8L, "   ");

        verify(messageMapper, never()).insert(any(ChatMessage.class));
        verify(sessionMapper, never()).updateById(any(ChatSession.class));
    }

    @Test
    void saveAssistantMessage_success_shouldInsertAndTouchSession() {
        chatHistoryService.saveAssistantMessage(8L, "好的，推荐如下");

        ArgumentCaptor<ChatMessage> captor = ArgumentCaptor.forClass(ChatMessage.class);
        verify(messageMapper).insert(captor.capture());
        assertThat(captor.getValue().getSessionId()).isEqualTo(8L);
        assertThat(captor.getValue().getRole()).isEqualTo(ChatRole.ASSISTANT.name());
        assertThat(captor.getValue().getContent()).isEqualTo("好的，推荐如下");
        verify(sessionMapper).updateById(any(ChatSession.class));
    }

    @Test
    void pageSessions_invalidParams_shouldThrowParamError() {
        assertThatThrownBy(() -> chatHistoryService.pageSessions(1L, 0, 10))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PARAM_ERROR);
        assertThatThrownBy(() -> chatHistoryService.pageSessions(1L, 1, 0))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PARAM_ERROR);
        assertThatThrownBy(() -> chatHistoryService.pageSessions(1L, 1, 51))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PARAM_ERROR);
        verify(sessionMapper, never()).selectPage(any(), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void pageSessions_shouldMapPage() {
        Page<ChatSession> page = new Page<>(1, 20, 1);
        page.setRecords(List.of(session(8L, 1L)));
        doReturn(page).when(sessionMapper).selectPage(any(), any());

        PageResponse<ChatSessionResponse> response = chatHistoryService.pageSessions(1L, 1, 20);

        assertThat(response.getTotal()).isEqualTo(1);
        assertThat(response.getRecords()).extracting(ChatSessionResponse::getId).containsExactly(8L);
    }

    @Test
    void listMessages_notOwned_shouldThrowSessionNotFound() {
        when(sessionMapper.selectOne(any())).thenReturn(null);

        assertThatThrownBy(() -> chatHistoryService.listMessages(1L, 8L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.SESSION_NOT_FOUND);
        verify(messageMapper, never()).selectList(any());
    }

    @Test
    void listMessages_success_shouldMapMessages() {
        when(sessionMapper.selectOne(any())).thenReturn(session(8L, 1L));
        when(messageMapper.selectList(any())).thenReturn(List.of(
                message(1L, 8L, "USER", "你好"),
                message(2L, 8L, "ASSISTANT", "你好，有什么可以帮你")));

        List<ChatMessageResponse> result = chatHistoryService.listMessages(1L, 8L);

        assertThat(result).extracting(ChatMessageResponse::getRole)
                .containsExactly("USER", "ASSISTANT");
    }

    @Test
    void deleteSession_noRows_shouldThrowSessionNotFound() {
        when(sessionMapper.delete(any())).thenReturn(0);

        assertThatThrownBy(() -> chatHistoryService.deleteSession(1L, 8L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.SESSION_NOT_FOUND);
    }

    @Test
    void deleteSession_success() {
        when(sessionMapper.delete(any())).thenReturn(1);

        chatHistoryService.deleteSession(1L, 8L);

        verify(sessionMapper, times(1)).delete(any());
    }

    private static ChatSession session(Long id, Long userId) {
        ChatSession session = new ChatSession();
        session.setId(id);
        session.setUserId(userId);
        session.setTitle("会话");
        session.setCreatedAt(LocalDateTime.of(2026, 1, 1, 10, 0));
        session.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 10, 0));
        return session;
    }

    private static ChatMessage message(Long id, Long sessionId, String role, String content) {
        ChatMessage message = new ChatMessage();
        message.setId(id);
        message.setSessionId(sessionId);
        message.setRole(role);
        message.setContent(content);
        message.setTokenCount(2);
        message.setCreatedAt(LocalDateTime.of(2026, 1, 1, 10, 0));
        return message;
    }
}
