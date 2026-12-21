package ermiao.travelserver.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import ermiao.travelserver.client.LlmClient;
import ermiao.travelserver.client.LlmGuard;
import ermiao.travelserver.client.LlmMessage;
import ermiao.travelserver.client.PromptLoader;
import ermiao.travelserver.common.ChatRole;
import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.common.LlmScene;
import ermiao.travelserver.common.TokenEstimator;
import ermiao.travelserver.common.TraceConstants;
import ermiao.travelserver.common.UserRole;
import ermiao.travelserver.common.UserStatus;
import ermiao.travelserver.config.LlmProperties;
import ermiao.travelserver.entity.ChatMessage;
import ermiao.travelserver.entity.SysUser;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.SysUserMapper;
import ermiao.travelserver.response.StreamChunk;
import ermiao.travelserver.response.StreamDone;
import ermiao.travelserver.response.StreamError;
import ermiao.travelserver.response.StreamSessionMeta;
import ermiao.travelserver.response.TravelPlanDetailResponse;
import ermiao.travelserver.response.TravelRecommend;
import ermiao.travelserver.service.ChatHistoryService;
import ermiao.travelserver.service.LlmQuotaService;
import ermiao.travelserver.service.LlmUsageService;
import ermiao.travelserver.service.TravelPlanService;
import ermiao.travelserver.service.TravelService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ScheduledFuture;

@Service
@RequiredArgsConstructor
public class TravelServiceImpl implements TravelService {

    private static final Logger log = LoggerFactory.getLogger(TravelServiceImpl.class);

    private final LlmProperties llmProperties;
    private final LlmClient llmClient;
    private final LlmGuard llmGuard;
    private final LlmQuotaService llmQuotaService;
    private final LlmUsageService llmUsageService;
    private final PromptLoader promptLoader;
    private final ObjectMapper objectMapper;
    private final ThreadPoolTaskExecutor llmStreamExecutor;
    private final ThreadPoolTaskScheduler sseHeartbeatScheduler;
    private final SysUserMapper userMapper;
    private final TravelPlanService travelPlanService;
    private final ChatHistoryService chatHistoryService;

    @Override
    public TravelPlanDetailResponse recommend(Long userId, String city, Integer days, BigDecimal budget) {
        SysUser user = requireActiveUser(userId);
        boolean quotaApplies = quotaAppliesTo(user);
        llmGuard.checkScene(LlmScene.RECOMMEND);

        String prompt = promptLoader.travelPlanPrompt(city, budget, days);
        llmGuard.checkInputLength(prompt.length());
        if (quotaApplies) {
            llmQuotaService.acquire(userId);
        }

        int promptTokens = TokenEstimator.estimate(prompt);
        long startedAt = System.currentTimeMillis();
        String response;
        try {
            response = llmClient.chat(null, prompt);
        } catch (Exception e) {
            llmUsageService.record(userId, LlmScene.RECOMMEND, promptTokens, 0,
                    elapsedMs(startedAt), false, e.getMessage());
            log.error("生成旅行规划失败, city={}, days={}, budget={}", city, days, budget, e);
            throw new BusinessException(ErrorCode.LLM_CALL_FAILED, e);
        }
        TravelRecommend recommend;
        try {
            recommend = parseResponse(response);
        } catch (BusinessException e) {
            llmUsageService.record(userId, LlmScene.RECOMMEND, promptTokens, TokenEstimator.estimate(response),
                    elapsedMs(startedAt), false, e.getMessage());
            throw e;
        }
        llmUsageService.record(userId, LlmScene.RECOMMEND, promptTokens, TokenEstimator.estimate(response),
                elapsedMs(startedAt), true, null);

        // 落库失败直接抛出，不能吞异常：否则前端拿不到 planId，用户以为已保存
        return travelPlanService.saveGenerated(userId, city, days, budget, recommend);
    }

    @Override
    public SseEmitter chat(Long userId, Long conversationId, String message) {
        SysUser user = requireActiveUser(userId);
        boolean quotaApplies = quotaAppliesTo(user);
        llmGuard.checkScene(LlmScene.CHAT);
        String sysPrompt = promptLoader.chatSystemPrompt();
        llmGuard.checkInputLength(sysPrompt.length() + message.length());
        if (quotaApplies) {
            llmQuotaService.acquire(userId);
        }

        ChatHistoryService.ChatContext context;
        List<LlmMessage> llmMessages;
        try {
            // 同步完成会话校验/创建、用户消息落库与上下文加载：
            // 参数或归属错误可以直接走统一 JSON 异常响应，而不是在 SSE 流里报错
            context = chatHistoryService.prepareChat(userId, conversationId, message);
            llmMessages = buildChatMessages(sysPrompt, context.messages());
        } catch (RuntimeException e) {
            // 尚未真正发起 LLM 调用，归还本次配额
            if (quotaApplies) {
                llmQuotaService.release(userId);
            }
            throw e;
        }

        SseEmitter emitter = new SseEmitter(llmProperties.getStreamTimeoutMs());
        LlmClient.StreamSession streamSession = new LlmClient.StreamSession();
        // TraceIdFilter 在请求线程返回后就会清理 MDC，异步线程需要手动传递
        String traceId = MDC.get(TraceConstants.TRACE_ID);

        // SSE 超时时取消上游 LLM 调用，避免客户端已断开而模型继续空跑
        emitter.onTimeout(() -> {
            log.warn("SSE 超时（{}ms），取消上游 LLM 调用", llmProperties.getStreamTimeoutMs());
            streamSession.cancel();
            emitter.complete();
        });
        emitter.onError(ex -> streamSession.cancel());
        emitter.onCompletion(streamSession::cancel);

        try {
            llmStreamExecutor.execute(() -> streamChat(emitter, streamSession, context,
                    sysPrompt, llmMessages, userId, traceId));
        } catch (TaskRejectedException e) {
            // 线程池已满或正在关闭：未发起 LLM 调用，归还配额并以脱敏错误事件结束
            if (quotaApplies) {
                llmQuotaService.release(userId);
            }
            log.warn("LLM 流式线程池拒绝任务, traceId={}", traceId);
            sendError(emitter, streamSession, ErrorCode.SERVICE_BUSY.getMessage(), traceId);
            emitter.complete();
        }
        return emitter;
    }

    /**
     * 构造对话上下文消息；超过 llm.max-input-chars 时从最旧的开始丢弃，保留最新一轮用户消息。
     */
    private List<LlmMessage> buildChatMessages(String sysPrompt, List<ChatMessage> history) {
        List<LlmMessage> messages = new ArrayList<>();
        int totalChars = sysPrompt.length();
        for (ChatMessage item : history) {
            if (ChatRole.SYSTEM.name().equals(item.getRole())) {
                continue;
            }
            LlmMessage llmMessage = new LlmMessage(toLlmRole(item.getRole()), item.getContent());
            messages.add(llmMessage);
            totalChars += charLength(llmMessage.content());
        }
        int maxChars = llmProperties.getMaxInputChars();
        while (messages.size() > 1 && maxChars > 0 && totalChars > maxChars) {
            LlmMessage removed = messages.remove(0);
            totalChars -= charLength(removed.content());
        }
        llmGuard.checkInputLength(totalChars);
        return messages;
    }

    private void streamChat(SseEmitter emitter, LlmClient.StreamSession streamSession,
                            ChatHistoryService.ChatContext context, String sysPrompt,
                            List<LlmMessage> llmMessages, Long userId, String traceId) {
        if (traceId != null) {
            MDC.put(TraceConstants.TRACE_ID, traceId);
        }
        ScheduledFuture<?> heartbeat = null;
        int promptTokens = estimatePromptTokens(sysPrompt, llmMessages);
        long startedAt = System.currentTimeMillis();
        boolean usageRecorded = false;
        try {
            heartbeat = startHeartbeat(emitter, streamSession);
            // 先把会话 ID 告知客户端，新会话在流式输出过程中也能继续提问 / 刷新历史列表
            sendData(emitter, new StreamSessionMeta().of(context.conversationId()), streamSession);

            String answer = llmClient.chatStream(sysPrompt, llmMessages,
                    content -> sendData(emitter, new StreamChunk().of(content), streamSession),
                    streamSession);

            if (streamSession.isCancelled()) {
                // 客户端已断开或超时：不保存未完成的回复，避免污染下一轮上下文
                llmUsageService.record(userId, LlmScene.CHAT, promptTokens, 0,
                        elapsedMs(startedAt), false, "cancelled");
                log.info("SSE 连接已结束，未保存未完成的助手回复: conversationId={}", context.conversationId());
                return;
            }
            chatHistoryService.saveAssistantMessage(context.conversationId(), answer);
            llmUsageService.record(userId, LlmScene.CHAT, promptTokens, TokenEstimator.estimate(answer),
                    elapsedMs(startedAt), true, null);
            usageRecorded = true;
            sendData(emitter, new StreamDone().of(context.conversationId()), streamSession);
            emitter.complete();
        } catch (Exception e) {
            if (streamSession.isCancelled()) {
                if (!usageRecorded) {
                    llmUsageService.record(userId, LlmScene.CHAT, promptTokens, 0,
                            elapsedMs(startedAt), false, "cancelled");
                }
                // 客户端已断开或 SSE 已超时：上游调用已取消，不要继续往关闭的响应写数据
                log.info("SSE 连接已结束，停止流式输出: {}", e.getMessage());
                return;
            }
            // 完整异常只记日志，回传给客户端的必须是脱敏文案
            if (!usageRecorded) {
                llmUsageService.record(userId, LlmScene.CHAT, promptTokens, 0,
                        elapsedMs(startedAt), false, e.getMessage());
            }
            log.error("流式调用失败: conversationId={}", context.conversationId(), e);
            sendError(emitter, streamSession, ErrorCode.LLM_CALL_FAILED.getMessage(), traceId);
            emitter.complete();
        } finally {
            if (heartbeat != null) {
                heartbeat.cancel(false);
            }
            MDC.remove(TraceConstants.TRACE_ID);
        }
    }

    private int estimatePromptTokens(String sysPrompt, List<LlmMessage> messages) {
        int tokens = TokenEstimator.estimate(sysPrompt);
        for (LlmMessage message : messages) {
            tokens += TokenEstimator.estimate(message.content());
        }
        return tokens;
    }

    private int charLength(String text) {
        return text == null ? 0 : text.length();
    }

    private long elapsedMs(long startedAt) {
        return Math.max(0, System.currentTimeMillis() - startedAt);
    }

    private String toLlmRole(String role) {
        if (ChatRole.USER.name().equals(role)) {
            return "user";
        }
        if (ChatRole.ASSISTANT.name().equals(role)) {
            return "assistant";
        }
        return role == null ? "user" : role.toLowerCase(Locale.ROOT);
    }

    private ScheduledFuture<?> startHeartbeat(SseEmitter emitter, LlmClient.StreamSession streamSession) {
        long heartbeatMs = llmProperties.getHeartbeatMs();
        if (heartbeatMs <= 0) {
            return null;
        }
        return sseHeartbeatScheduler.scheduleAtFixedRate(() -> {
            if (streamSession.isCancelled()) {
                return;
            }
            try {
                emitter.send(SseEmitter.event().comment("keep-alive"));
            } catch (Exception e) {
                log.debug("SSE 心跳发送失败，客户端可能已断开: {}", e.getMessage());
                streamSession.cancel();
            }
        }, Duration.ofMillis(heartbeatMs));
    }

    /**
     * 发送 SSE 错误事件。失败只记日志，不再向上抛，避免关闭响应时二次异常。
     */
    private void sendError(SseEmitter emitter, LlmClient.StreamSession streamSession, String message, String traceId) {
        try {
            sendData(emitter, new StreamError().of(message, traceId), streamSession);
        } catch (Exception e) {
            log.warn("发送 SSE 错误事件失败: {}", e.getMessage());
        }
    }

    private void sendData(SseEmitter emitter, Object payload, LlmClient.StreamSession streamSession) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            emitter.send(SseEmitter.event().data(json));
        } catch (Exception e) {
            // 写失败通常意味着客户端已断开 / SSE 已结束，取消上游调用
            streamSession.cancel();
            throw new RuntimeException("SSE 发送失败", e);
        }
    }

    private TravelRecommend parseResponse(String response) {
        if (response == null || response.isBlank()) {
            log.warn("LLM 返回内容为空");
            throw new BusinessException(ErrorCode.LLM_RESPONSE_INVALID);
        }
        try {
            TravelRecommend recommend = objectMapper.readValue(response, TravelRecommend.class);
            if (recommend.getDailyItinerary() == null || recommend.getDailyItinerary().isEmpty()) {
                log.warn("LLM 返回的行程缺少 dailyItinerary");
                throw new BusinessException(ErrorCode.LLM_RESPONSE_INVALID);
            }
            return recommend;
        } catch (JsonProcessingException e) {
            log.error("解析 LLM 返回 JSON 失败", e);
            throw new BusinessException(ErrorCode.LLM_RESPONSE_INVALID, e);
        }
    }

    private SysUser requireActiveUser(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        if (!UserStatus.ACTIVE.name().equals(user.getStatus())) {
            throw new BusinessException(ErrorCode.ACCOUNT_DISABLED);
        }
        return user;
    }

    /**
     * 管理员账号的 LLM 使用量不受 llm.daily-quota 配置限制，调用仍正常记录 llm_call_log。
     */
    private boolean quotaAppliesTo(SysUser user) {
        return !UserRole.ADMIN.name().equals(user.getRole());
    }
}
