package ermiao.travelserver.response;

import ermiao.travelserver.entity.ChatMessage;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 历史消息列表项。
 */
@Schema(description = "对话消息")
@Data
public class ChatMessageResponse {

    @Schema(description = "消息 ID")
    private Long id;

    @Schema(description = "角色：USER / ASSISTANT / SYSTEM")
    private String role;

    @Schema(description = "消息内容")
    private String content;

    @Schema(description = "估算 token 数")
    private Integer tokenCount;

    @Schema(description = "创建时间")
    private LocalDateTime createdAt;

    public static ChatMessageResponse from(ChatMessage message) {
        ChatMessageResponse response = new ChatMessageResponse();
        response.setId(message.getId());
        response.setRole(message.getRole());
        response.setContent(message.getContent());
        response.setTokenCount(message.getTokenCount());
        response.setCreatedAt(message.getCreatedAt());
        return response;
    }
}
