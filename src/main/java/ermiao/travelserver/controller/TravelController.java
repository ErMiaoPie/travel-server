package ermiao.travelserver.controller;

import ermiao.travelserver.request.ChatRequest;
import ermiao.travelserver.common.Result;
import ermiao.travelserver.response.TravelRecommend;
import ermiao.travelserver.request.TravelRequest;
import ermiao.travelserver.service.TravelService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Tag(name = "旅行规划", description = "AI 行程生成与流式对话")
@RestController
@RequestMapping("/api/travel")
public class TravelController {

    @Autowired
    private TravelService travelService;

    @Operation(summary = "生成旅行规划",
            description = "根据城市、天数、预算调用 LLM 生成结构化行程，结果通过统一 Result 包装返回")
    @PostMapping("/recommend")
    public Result<TravelRecommend> recommend(@Valid @RequestBody TravelRequest request) {
        TravelRecommend travelRecommend = travelService.recommend(request.getCity(), request.getDays(), request.getBudget());
        return Result.ok(travelRecommend);
    }

    @Operation(summary = "SSE 流式对话",
            description = "返回 text/event-stream。每个事件的 data 为 JSON："
                    + "{\"type\":\"chunk\",\"content\":\"...\"} 表示增量文本，"
                    + "{\"done\":true} 表示正常结束，"
                    + "{\"error\":\"...\"} 表示发生错误。"
                    + "Swagger UI 不擅长展示流式响应，建议使用 curl -N 测试。")
    @PostMapping(value = "/chat", produces = "text/event-stream")
    public SseEmitter chat(@Valid @RequestBody ChatRequest request) {
        return travelService.chat(request.getMessage());
    }
}
