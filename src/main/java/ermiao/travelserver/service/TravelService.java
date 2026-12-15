package ermiao.travelserver.service;

import ermiao.travelserver.response.TravelPlanDetailResponse;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.math.BigDecimal;

/**
 * 旅行规划业务接口。
 */
public interface TravelService {

    /**
     * 调用 LLM 生成结构化旅行规划，并落库返回行程详情（含 planId）。
     */
    TravelPlanDetailResponse recommend(Long userId, String city, Integer days, BigDecimal budget);

    /**
     * SSE 流式对话（支持多轮上下文）。
     * <p>
     * conversationId 为 null 时新建会话；不为 null 时继续已有会话（校验归属）。
     */
    SseEmitter chat(Long userId, Long conversationId, String message);
}
