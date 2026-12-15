package ermiao.travelserver.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "流式对话请求")
@Data
public class ChatRequest {
    @Schema(description = "用户消息", example = "帮我规划一个杭州三日游", maxLength = 200)
    @NotBlank(message = "消息不能为空")
    @Size(max = 200, message = "消息长度不能超过200个字符")
    private String message;

    @Schema(description = "会话 ID：不传表示新建会话，传入已有会话 ID 表示继续该会话", example = "1")
    @Positive(message = "会话 ID 不合法")
    private Long conversationId;
}
