package ermiao.travelserver.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Schema(description = "足迹打卡请求")
@Data
public class FootprintRequest {

    @Schema(description = "城市 ID", example = "1")
    @NotNull(message = "城市 ID 不能为空")
    @Positive(message = "城市 ID 不合法")
    private Long cityId;
}
