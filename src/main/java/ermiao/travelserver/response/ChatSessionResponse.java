package ermiao.travelserver.response;

import ermiao.travelserver.entity.ChatSession;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会话列表项。
 */
@Schema(description = "对话会话")
@Data
public class ChatSessionResponse {

    @Schema(description = "会话 ID")
    private Long id;

    @Schema(description = "会话标题（默认取首条用户消息）")
    private String title;

    @Schema(description = "创建时间")
    private LocalDateTime createdAt;

    @Schema(description = "最后活跃时间")
    private LocalDateTime updatedAt;

    public static ChatSessionResponse from(ChatSession session) {
        ChatSessionResponse response = new ChatSessionResponse();
        response.setId(session.getId());
        response.setTitle(session.getTitle());
        response.setCreatedAt(session.getCreatedAt());
        response.setUpdatedAt(session.getUpdatedAt());
        return response;
    }
}
