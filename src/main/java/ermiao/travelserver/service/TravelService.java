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
     * SSE 流式对话。
     */
    SseEmitter chat(String message);
}
