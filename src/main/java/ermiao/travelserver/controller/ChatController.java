package ermiao.travelserver.controller;

import ermiao.travelserver.request.ChatRequest;
import ermiao.travelserver.security.LoginUser;
import ermiao.travelserver.service.TravelService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Tag(name = "AI 对话", description = "SSE 流式对话")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/travel")
@RequiredArgsConstructor
public class ChatController {

    private final TravelService travelService;

    @Operation(summary = "SSE 流式对话",
            description = "返回 text/event-stream。请求体可选 conversationId：不传新建会话，传已有会话 ID 继续多轮对话。"
                    + "每个事件的 data 为 JSON："
                    + "{\"type\":\"session\",\"conversationId\":1} 表示本次对话所属会话，"
                    + "{\"type\":\"chunk\",\"content\":\"...\"} 表示增量文本，"
                    + "{\"type\":\"done\",\"done\":true,\"conversationId\":1} 表示正常结束，"
                    + "{\"type\":\"error\",\"error\":\"...\",\"traceId\":\"...\"} 表示发生错误。"
                    + "Swagger UI 不擅长展示流式响应，建议使用 curl -N 测试。")
    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chat(@AuthenticationPrincipal LoginUser loginUser,
                           @Valid @RequestBody ChatRequest request) {
        return travelService.chat(
                LoginUser.require(loginUser).id(),
                request.getConversationId(),
                request.getMessage());
    }
}
