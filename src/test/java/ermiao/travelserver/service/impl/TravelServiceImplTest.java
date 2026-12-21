package ermiao.travelserver.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import ermiao.travelserver.client.LlmClient;
import ermiao.travelserver.client.LlmGuard;
import ermiao.travelserver.client.LlmMessage;
import ermiao.travelserver.client.PromptLoader;
import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.common.LlmScene;
import ermiao.travelserver.common.UserRole;
import ermiao.travelserver.common.UserStatus;
import ermiao.travelserver.config.LlmProperties;
import ermiao.travelserver.entity.ChatMessage;
import ermiao.travelserver.entity.SysUser;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.SysUserMapper;
import ermiao.travelserver.response.TravelPlanDetailResponse;
import ermiao.travelserver.response.TravelRecommend;
import ermiao.travelserver.service.ChatHistoryService;
import ermiao.travelserver.service.LlmQuotaService;
import ermiao.travelserver.service.LlmUsageService;
import ermiao.travelserver.service.TravelPlanService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TravelServiceImplTest {

    @Mock
    private LlmClient llmClient;
    @Mock
    private LlmGuard llmGuard;
    @Mock
    private LlmQuotaService llmQuotaService;
    @Mock
    private LlmUsageService llmUsageService;
    @Mock
    private PromptLoader promptLoader;
    @Mock
    private ThreadPoolTaskExecutor llmStreamExecutor;
    @Mock
    private ThreadPoolTaskScheduler sseHeartbeatScheduler;
    @Mock
    private SysUserMapper userMapper;
    @Mock
    private TravelPlanService travelPlanService;
    @Mock
    private ChatHistoryService chatHistoryService;

    private LlmProperties llmProperties;
    private TravelServiceImpl travelService;

    @BeforeEach
    void setUp() {
        llmProperties = new LlmProperties();
        llmProperties.setStreamTimeoutMs(0);
        llmProperties.setHeartbeatMs(0);
        llmProperties.setMaxInputChars(4000);
        llmProperties.setDailyQuota(3);
        travelService = new TravelServiceImpl(llmProperties, llmClient, llmGuard, llmQuotaService,
                llmUsageService, promptLoader, new ObjectMapper(), llmStreamExecutor, sseHeartbeatScheduler,
                userMapper, travelPlanService, chatHistoryService);
    }

    // ---------- recommend ----------

    @Test
    void recommend_success_shouldAcquireQuotaRecordUsageAndSavePlan() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, UserRole.USER, UserStatus.ACTIVE));
        when(promptLoader.travelPlanPrompt(eq("杭州"), any(), eq(3))).thenReturn("prompt");
        when(llmClient.chat(null, "prompt")).thenReturn(validRecommendJson());
        TravelPlanDetailResponse saved = new TravelPlanDetailResponse();
        saved.setId(88L);
        when(travelPlanService.saveGenerated(eq(1L), eq("杭州"), eq(3), any(), any(TravelRecommend.class)))
                .thenReturn(saved);

        TravelPlanDetailResponse response = travelService.recommend(1L, "杭州", 3, new BigDecimal("3000"));

        assertThat(response.getId()).isEqualTo(88L);
        verify(llmQuotaService).acquire(1L);
        verify(llmUsageService).record(eq(1L), eq(LlmScene.RECOMMEND), anyInt(), anyInt(),
                anyLong(), eq(true), isNull());
        ArgumentCaptor<TravelRecommend> contentCaptor = ArgumentCaptor.forClass(TravelRecommend.class);
        verify(travelPlanService).saveGenerated(eq(1L), eq("杭州"), eq(3),
                eq(new BigDecimal("3000")), contentCaptor.capture());
        assertThat(contentCaptor.getValue().getCity()).isEqualTo("杭州");
        assertThat(contentCaptor.getValue().getDailyItinerary()).hasSize(1);
    }

    @Test
    void recommend_adminUser_shouldSkipQuota() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, UserRole.ADMIN, UserStatus.ACTIVE));
        when(promptLoader.travelPlanPrompt(any(), any(), any())).thenReturn("prompt");
        when(llmClient.chat(null, "prompt")).thenReturn(validRecommendJson());
        when(travelPlanService.saveGenerated(any(), any(), any(), any(), any()))
                .thenReturn(new TravelPlanDetailResponse());

        travelService.recommend(1L, "杭州", 3, BigDecimal.TEN);

        verify(llmQuotaService, never()).acquire(any());
    }

    @Test
    void recommend_missingUser_shouldThrowUnauthorized() {
        when(userMapper.selectById(1L)).thenReturn(null);

        assertThatThrownBy(() -> travelService.recommend(1L, "杭州", 3, BigDecimal.TEN))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        verifyNoInteractions(llmClient);
    }

    @Test
    void recommend_disabledUser_shouldThrowAccountDisabled() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, UserRole.USER, UserStatus.DISABLED));

        assertThatThrownBy(() -> travelService.recommend(1L, "杭州", 3, BigDecimal.TEN))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ACCOUNT_DISABLED);
    }

    @Test
    void recommend_sceneNotAllowed_shouldThrowAndNotAcquireQuota() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, UserRole.USER, UserStatus.ACTIVE));
        doThrow(new BusinessException(ErrorCode.LLM_SCENE_NOT_ALLOWED))
                .when(llmGuard).checkScene(LlmScene.RECOMMEND);

        assertThatThrownBy(() -> travelService.recommend(1L, "杭州", 3, BigDecimal.TEN))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.LLM_SCENE_NOT_ALLOWED);
        verify(llmQuotaService, never()).acquire(any());
    }

    @Test
    void recommend_inputTooLong_shouldThrowAndNotAcquireQuota() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, UserRole.USER, UserStatus.ACTIVE));
        when(promptLoader.travelPlanPrompt(any(), any(), any())).thenReturn("prompt");
        doThrow(new BusinessException(ErrorCode.INPUT_TOO_LONG)).when(llmGuard).checkInputLength(anyInt());

        assertThatThrownBy(() -> travelService.recommend(1L, "杭州", 3, BigDecimal.TEN))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INPUT_TOO_LONG);
        verify(llmQuotaService, never()).acquire(any());
    }

    @Test
    void recommend_llmFailure_shouldRecordFailureAndThrowLlmCallFailed() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, UserRole.USER, UserStatus.ACTIVE));
        when(promptLoader.travelPlanPrompt(any(), any(), any())).thenReturn("prompt");
        when(llmClient.chat(null, "prompt")).thenThrow(new RuntimeException("boom"));

        assertThatThrownBy(() -> travelService.recommend(1L, "杭州", 3, BigDecimal.TEN))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.LLM_CALL_FAILED);
        verify(llmUsageService).record(eq(1L), eq(LlmScene.RECOMMEND), anyInt(), eq(0),
                anyLong(), eq(false), eq("boom"));
        verify(travelPlanService, never()).saveGenerated(any(), any(), any(), any(), any());
    }

    @Test
    void recommend_blankResponse_shouldThrowResponseInvalid() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, UserRole.USER, UserStatus.ACTIVE));
        when(promptLoader.travelPlanPrompt(any(), any(), any())).thenReturn("prompt");
        when(llmClient.chat(null, "prompt")).thenReturn("   ");

        assertThatThrownBy(() -> travelService.recommend(1L, "杭州", 3, BigDecimal.TEN))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.LLM_RESPONSE_INVALID);
        verify(llmUsageService).record(eq(1L), eq(LlmScene.RECOMMEND), anyInt(), eq(0),
                anyLong(), eq(false), any());
    }

    @Test
    void recommend_invalidJson_shouldThrowResponseInvalid() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, UserRole.USER, UserStatus.ACTIVE));
        when(promptLoader.travelPlanPrompt(any(), any(), any())).thenReturn("prompt");
        when(llmClient.chat(null, "prompt")).thenReturn("not-json");

        assertThatThrownBy(() -> travelService.recommend(1L, "杭州", 3, BigDecimal.TEN))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.LLM_RESPONSE_INVALID);
    }

    @Test
    void recommend_emptyItinerary_shouldThrowResponseInvalid() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, UserRole.USER, UserStatus.ACTIVE));
        when(promptLoader.travelPlanPrompt(any(), any(), any())).thenReturn("prompt");
        when(llmClient.chat(null, "prompt")).thenReturn("{\"city\":\"杭州\",\"days\":3,\"dailyItinerary\":[]}");

        assertThatThrownBy(() -> travelService.recommend(1L, "杭州", 3, BigDecimal.TEN))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.LLM_RESPONSE_INVALID);
    }

    @Test
    void recommend_saveFailure_shouldPropagate() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, UserRole.USER, UserStatus.ACTIVE));
        when(promptLoader.travelPlanPrompt(any(), any(), any())).thenReturn("prompt");
        when(llmClient.chat(null, "prompt")).thenReturn(validRecommendJson());
        when(travelPlanService.saveGenerated(any(), any(), any(), any(), any()))
                .thenThrow(new RuntimeException("db down"));

        assertThatThrownBy(() -> travelService.recommend(1L, "杭州", 3, BigDecimal.TEN))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
        verify(llmUsageService).record(eq(1L), eq(LlmScene.RECOMMEND), anyInt(), anyInt(),
                anyLong(), eq(true), isNull());
    }

    // ---------- chat (SSE) ----------

    @Test
    void chat_success_shouldEmitSessionChunkDoneAndSaveAssistantMessage() throws Exception {
        prepareChatSuccess();
        runExecutorInline();
        when(llmClient.chatStream(eq("sys"), anyList(), any(), any())).thenAnswer(invocation -> {
            Consumer<String> consumer = invocation.getArgument(2);
            consumer.accept("你好，");
            consumer.accept("世界");
            return "你好，世界";
        });

        SseEmitter emitter = travelService.chat(1L, null, "你好");

        List<String> payloads = sentPayloads(emitter);
        assertThat(payloads).anyMatch(p -> p.contains("\"type\":\"session\"") && p.contains("\"conversationId\":10"));
        assertThat(payloads).anyMatch(p -> p.contains("\"type\":\"chunk\"") && p.contains("你好，"));
        assertThat(payloads).anyMatch(p -> p.contains("\"type\":\"chunk\"") && p.contains("世界"));
        assertThat(payloads).anyMatch(p -> p.contains("\"type\":\"done\"") && p.contains("\"done\":true"));
        verify(llmQuotaService).acquire(1L);
        verify(chatHistoryService).saveAssistantMessage(10L, "你好，世界");
        verify(llmUsageService).record(eq(1L), eq(LlmScene.CHAT), anyInt(), anyInt(),
                anyLong(), eq(true), isNull());
    }

    @Test
    void chat_adminUser_shouldSkipQuota() throws Exception {
        SysUser admin = user(1L, UserRole.ADMIN, UserStatus.ACTIVE);
        when(userMapper.selectById(1L)).thenReturn(admin);
        when(promptLoader.chatSystemPrompt()).thenReturn("sys");
        when(chatHistoryService.prepareChat(1L, null, "你好"))
                .thenReturn(new ChatHistoryService.ChatContext(10L, List.of(chatMessage("USER", "你好"))));
        doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(0)).run();
            return null;
        }).when(llmStreamExecutor).execute(any(Runnable.class));
        when(llmClient.chatStream(eq("sys"), anyList(), any(), any())).thenReturn("回答");

        travelService.chat(1L, null, "你好");

        verify(llmQuotaService, never()).acquire(any());
    }

    @Test
    void chat_prepareChatFailure_shouldReleaseQuotaAndRethrow() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, UserRole.USER, UserStatus.ACTIVE));
        when(promptLoader.chatSystemPrompt()).thenReturn("sys");
        when(chatHistoryService.prepareChat(1L, 99L, "你好"))
                .thenThrow(new BusinessException(ErrorCode.SESSION_NOT_FOUND));

        assertThatThrownBy(() -> travelService.chat(1L, 99L, "你好"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.SESSION_NOT_FOUND);
        verify(llmQuotaService).acquire(1L);
        verify(llmQuotaService).release(1L);
        verifyNoInteractions(llmClient, llmStreamExecutor);
    }

    @Test
    void chat_initialInputTooLong_shouldThrowAndNotAcquireQuota() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, UserRole.USER, UserStatus.ACTIVE));
        when(promptLoader.chatSystemPrompt()).thenReturn("sys");
        doThrow(new BusinessException(ErrorCode.INPUT_TOO_LONG)).when(llmGuard).checkInputLength(anyInt());

        assertThatThrownBy(() -> travelService.chat(1L, null, "你好"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INPUT_TOO_LONG);
        verify(llmQuotaService, never()).acquire(any());
        verifyNoInteractions(chatHistoryService);
    }

    @Test
    void chat_taskRejected_shouldReleaseQuotaAndEmitError() {
        prepareChatSuccess();
        doThrow(new TaskRejectedException("pool full"))
                .when(llmStreamExecutor).execute(any(Runnable.class));

        SseEmitter emitter = travelService.chat(1L, null, "你好");

        verify(llmQuotaService).release(1L);
        verifyNoInteractions(llmClient);
        assertThat(sentPayloads(emitter))
                .anyMatch(p -> p.contains("\"type\":\"error\"")
                        && p.contains(ErrorCode.SERVICE_BUSY.getMessage()));
    }

    @Test
    void chat_streamFailure_shouldRecordFailureAndEmitError() throws Exception {
        prepareChatSuccess();
        runExecutorInline();
        when(llmClient.chatStream(eq("sys"), anyList(), any(), any()))
                .thenThrow(new IOException("upstream down"));

        SseEmitter emitter = travelService.chat(1L, null, "你好");

        verify(chatHistoryService, never()).saveAssistantMessage(any(), any());
        verify(llmUsageService).record(eq(1L), eq(LlmScene.CHAT), anyInt(), eq(0),
                anyLong(), eq(false), eq("upstream down"));
        assertThat(sentPayloads(emitter))
                .anyMatch(p -> p.contains("\"type\":\"error\"")
                        && p.contains(ErrorCode.LLM_CALL_FAILED.getMessage()));
    }

    @Test
    void chat_cancelledStream_shouldRecordCancelledAndNotSaveMessage() throws Exception {
        prepareChatSuccess();
        runExecutorInline();
        when(llmClient.chatStream(eq("sys"), anyList(), any(), any())).thenAnswer(invocation -> {
            LlmClient.StreamSession session = invocation.getArgument(3);
            session.cancel();
            return "partial";
        });

        SseEmitter emitter = travelService.chat(1L, null, "你好");

        verify(chatHistoryService, never()).saveAssistantMessage(any(), any());
        verify(llmUsageService).record(eq(1L), eq(LlmScene.CHAT), anyInt(), eq(0),
                anyLong(), eq(false), eq("cancelled"));
        assertThat(sentPayloads(emitter)).noneMatch(p -> p.contains("\"type\":\"done\""));
    }

    @Test
    @SuppressWarnings("unchecked")
    void chat_exceedsMaxInputChars_shouldDropOldestMessages() throws Exception {
        llmProperties.setMaxInputChars(25);
        when(userMapper.selectById(1L)).thenReturn(user(1L, UserRole.USER, UserStatus.ACTIVE));
        when(promptLoader.chatSystemPrompt()).thenReturn("sys");
        List<ChatMessage> history = List.of(
                chatMessage("SYSTEM", "ignored-system"),
                chatMessage("USER", "aaaaaaaaaa"),
                chatMessage("ASSISTANT", "bbbbbbbbbb"),
                chatMessage("USER", "cccccccccc"));
        when(chatHistoryService.prepareChat(1L, null, "你好"))
                .thenReturn(new ChatHistoryService.ChatContext(10L, history));
        doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(0)).run();
            return null;
        }).when(llmStreamExecutor).execute(any(Runnable.class));
        when(llmClient.chatStream(eq("sys"), anyList(), any(), any())).thenReturn("ok");

        travelService.chat(1L, null, "你好");

        ArgumentCaptor<List<LlmMessage>> captor = ArgumentCaptor.forClass(List.class);
        verify(llmClient).chatStream(eq("sys"), captor.capture(), any(), any());
        assertThat(captor.getValue()).extracting(LlmMessage::content)
                .containsExactly("bbbbbbbbbb", "cccccccccc");
        assertThat(captor.getValue()).extracting(LlmMessage::role)
                .containsExactly("assistant", "user");
        verify(llmGuard).checkInputLength(3 + 10 + 10);
    }

    @Test
    @SuppressWarnings("unchecked")
    void chat_heartbeatEnabled_shouldScheduleAndCancelHeartbeat() throws Exception {
        llmProperties.setHeartbeatMs(1000);
        prepareChatSuccess();
        runExecutorInline();
        ScheduledFuture<?> future = mock(ScheduledFuture.class);
        doReturn(future).when(sseHeartbeatScheduler)
                .scheduleAtFixedRate(any(Runnable.class), any(Duration.class));
        when(llmClient.chatStream(eq("sys"), anyList(), any(), any())).thenReturn("ok");

        travelService.chat(1L, null, "你好");

        verify(sseHeartbeatScheduler).scheduleAtFixedRate(any(Runnable.class), eq(Duration.ofMillis(1000)));
        verify(future).cancel(false);
    }

    private void prepareChatSuccess() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, UserRole.USER, UserStatus.ACTIVE));
        when(promptLoader.chatSystemPrompt()).thenReturn("sys");
        when(chatHistoryService.prepareChat(1L, null, "你好"))
                .thenReturn(new ChatHistoryService.ChatContext(10L, List.of(chatMessage("USER", "你好"))));
    }

    private void runExecutorInline() {
        doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(0)).run();
            return null;
        }).when(llmStreamExecutor).execute(any(Runnable.class));
    }

    @SuppressWarnings("unchecked")
    private static List<String> sentPayloads(SseEmitter emitter) {
        Set<ResponseBodyEmitter.DataWithMediaType> attempts =
                (Set<ResponseBodyEmitter.DataWithMediaType>) ReflectionTestUtils.getField(emitter, "earlySendAttempts");
        List<String> payloads = new ArrayList<>();
        if (attempts != null) {
            for (ResponseBodyEmitter.DataWithMediaType attempt : attempts) {
                if (attempt.getData() instanceof String text) {
                    payloads.add(text);
                }
            }
        }
        return payloads;
    }

    private static String validRecommendJson() {
        return "{\"city\":\"杭州\",\"days\":3,\"totalBudget\":3000,"
                + "\"dailyItinerary\":[{\"day\":1,\"morning\":{\"spot\":\"西湖\"}}],"
                + "\"tips\":[\"带伞\"]}";
    }

    private static SysUser user(Long id, UserRole role, UserStatus status) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setUsername("alice");
        user.setRole(role.name());
        user.setStatus(status.name());
        return user;
    }

    private static ChatMessage chatMessage(String role, String content) {
        ChatMessage message = new ChatMessage();
        message.setRole(role);
        message.setContent(content);
        return message;
    }
}
