package ermiao.travelserver.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "流式对话请求")
@Data
public class ChatRequest {
    @Schema(description = "用户消息", example = "帮我规划一个杭州三日游", maxLength = 200)
    @NotBlank(message = "消息不能为空")
    @Size(max = 200, message = "消息长度不能超过200个字符")
    private String message;
}
