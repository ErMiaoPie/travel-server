package ermiao.travelserver.controller;

import ermiao.travelserver.common.Result;
import ermiao.travelserver.response.ChatMessageResponse;
import ermiao.travelserver.response.ChatSessionResponse;
import ermiao.travelserver.response.PageResponse;
import ermiao.travelserver.security.LoginUser;
import ermiao.travelserver.service.ChatHistoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "对话历史", description = "会话列表、历史消息、删除会话")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/chat/sessions")
@RequiredArgsConstructor
public class ChatSessionController {

    private final ChatHistoryService chatHistoryService;

    @Operation(summary = "分页查询我的会话", description = "按最近活跃时间倒序，page 从 1 开始，size 最大 50")
    @GetMapping
    public Result<PageResponse<ChatSessionResponse>> page(
            @AuthenticationPrincipal LoginUser loginUser,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        return Result.ok(chatHistoryService.pageSessions(LoginUser.require(loginUser).id(), page, size));
    }

    @Operation(summary = "查询会话历史消息", description = "按消息时间正序返回；不存在、已删除或非本人会话均返回 404")
    @GetMapping("/{id}/messages")
    public Result<List<ChatMessageResponse>> messages(@AuthenticationPrincipal LoginUser loginUser,
                                                      @PathVariable Long id) {
        return Result.ok(chatHistoryService.listMessages(LoginUser.require(loginUser).id(), id));
    }

    @Operation(summary = "删除会话", description = "逻辑删除，只能删除自己的会话；会话下的消息不再可访问")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@AuthenticationPrincipal LoginUser loginUser,
                               @PathVariable Long id) {
        chatHistoryService.deleteSession(LoginUser.require(loginUser).id(), id);
        return Result.ok();
    }
}
