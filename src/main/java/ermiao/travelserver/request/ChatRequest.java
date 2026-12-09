package ermiao.travelserver.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Schema(description = "流式对话请求")
@Data
public class ChatRequest {
    @Schema(description = "用户消息", example = "帮我规划一个杭州三日游")
    @NotNull(message = "消息不能为空")
    private String message;
}
