package ermiao.travelserver.entity;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ChatRequest {
    @NotNull(message = "消息不能为空")
    private String message;
}
