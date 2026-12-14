package ermiao.travelserver.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import ermiao.travelserver.client.LlmClient;
import ermiao.travelserver.client.PromptLoader;
import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.common.TraceConstants;
import ermiao.travelserver.common.UserStatus;
import ermiao.travelserver.config.LlmProperties;
import ermiao.travelserver.entity.SysUser;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.SysUserMapper;
import ermiao.travelserver.response.StreamChunk;
import ermiao.travelserver.response.StreamDone;
import ermiao.travelserver.response.StreamError;
import ermiao.travelserver.response.TravelPlanDetailResponse;
import ermiao.travelserver.response.TravelRecommend;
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
import java.util.concurrent.ScheduledFuture;

@Service
@RequiredArgsConstructor
public class TravelServiceImpl implements TravelService {

    private static final Logger log = LoggerFactory.getLogger(TravelServiceImpl.class);

    private final LlmProperties llmProperties;
    private final LlmClient llmClient;
    private final PromptLoader promptLoader;
    private final ObjectMapper objectMapper;
    private final ThreadPoolTaskExecutor llmStreamExecutor;
    private final ThreadPoolTaskScheduler sseHeartbeatScheduler;
    private final SysUserMapper userMapper;
    private final TravelPlanService travelPlanService;

    @Override
    public TravelPlanDetailResponse recommend(Long userId, String city, Integer days, BigDecimal budget) {
        requireActiveUser(userId);

        String prompt = promptLoader.travelPlanPrompt(city, budget, days);
        String response;
        try {
            response = llmClient.chat(null, prompt);
        } catch (Exception e) {
            log.error("生成旅行规划失败, city={}, days={}, budget={}", city, days, budget, e);
            throw new BusinessException(ErrorCode.LLM_CALL_FAILED, e);
        }
        TravelRecommend recommend = parseResponse(response);

        // 落库失败直接抛出，不能吞异常：否则前端拿不到 planId，用户以为已保存
        return travelPlanService.saveGenerated(userId, city, days, budget, recommend);
    }

    @Override
    public SseEmitter chat(String message) {
        SseEmitter emitter = new SseEmitter(llmProperties.getStreamTimeoutMs());
        LlmClient.StreamSession session = new LlmClient.StreamSession();
        // TraceIdFilter 在请求线程返回后就会清理 MDC，异步线程需要手动传递
        String traceId = MDC.get(TraceConstants.TRACE_ID);

        // SSE 超时时取消上游 LLM 调用，避免客户端已断开而模型继续空跑
        emitter.onTimeout(() -> {
            log.warn("SSE 超时（{}ms），取消上游 LLM 调用", llmProperties.getStreamTimeoutMs());
            session.cancel();
            emitter.complete();
        });
        emitter.onError(ex -> session.cancel());
        emitter.onCompletion(session::cancel);

        try {
            llmStreamExecutor.execute(() -> streamChat(emitter, session, message, traceId));
        } catch (TaskRejectedException e) {
            // 线程池已满或正在关闭：不无限堆积任务，直接以脱敏错误事件结束
            log.warn("LLM 流式线程池拒绝任务, traceId={}", traceId);
            sendError(emitter, session, ErrorCode.SERVICE_BUSY.getMessage(), traceId);
            emitter.complete();
        }
        return emitter;
    }

    private void streamChat(SseEmitter emitter, LlmClient.StreamSession session, String message, String traceId) {
        if (traceId != null) {
            MDC.put(TraceConstants.TRACE_ID, traceId);
        }
        ScheduledFuture<?> heartbeat = null;
        try {
            heartbeat = startHeartbeat(emitter, session);
            String sysPrompt = promptLoader.chatSystemPrompt();
            llmClient.chatStream(sysPrompt, message,
                    content -> sendData(emitter, new StreamChunk().of(content), session),
                    session);

            sendData(emitter, new StreamDone().of(), session);
            emitter.complete();
        } catch (Exception e) {
            if (session.isCancelled()) {
                // 客户端已断开或 SSE 已超时：上游调用已取消，不要继续往关闭的响应写数据
                log.info("SSE 连接已结束，停止流式输出: {}", e.getMessage());
                return;
            }
            // 完整异常只记日志，回传给客户端的必须是脱敏文案
            log.error("流式调用失败", e);
            sendError(emitter, session, ErrorCode.LLM_CALL_FAILED.getMessage(), traceId);
            emitter.complete();
        } finally {
            if (heartbeat != null) {
                heartbeat.cancel(false);
            }
            MDC.remove(TraceConstants.TRACE_ID);
        }
    }

    private ScheduledFuture<?> startHeartbeat(SseEmitter emitter, LlmClient.StreamSession session) {
        long heartbeatMs = llmProperties.getHeartbeatMs();
        if (heartbeatMs <= 0) {
            return null;
        }
        return sseHeartbeatScheduler.scheduleAtFixedRate(() -> {
            if (session.isCancelled()) {
                return;
            }
            try {
                emitter.send(SseEmitter.event().comment("keep-alive"));
            } catch (Exception e) {
                log.debug("SSE 心跳发送失败，客户端可能已断开: {}", e.getMessage());
                session.cancel();
            }
        }, Duration.ofMillis(heartbeatMs));
    }

    /**
     * 发送 SSE 错误事件。失败只记日志，不再向上抛，避免关闭响应时二次异常。
     */
    private void sendError(SseEmitter emitter, LlmClient.StreamSession session, String message, String traceId) {
        try {
            sendData(emitter, new StreamError().of(message, traceId), session);
        } catch (Exception e) {
            log.warn("发送 SSE 错误事件失败: {}", e.getMessage());
        }
    }

    private void sendData(SseEmitter emitter, Object payload, LlmClient.StreamSession session) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            emitter.send(SseEmitter.event().data(json));
        } catch (Exception e) {
            // 写失败通常意味着客户端已断开 / SSE 已结束，取消上游调用
            session.cancel();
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
}
