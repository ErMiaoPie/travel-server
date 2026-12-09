package ermiao.travelserver.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.Data;

@Schema(description = "旅行规划请求")
@Data
public class TravelRequest {
    @Schema(description = "目的地城市", example = "杭州")
    @NotNull(message = "城市不能为空")
    private String city;
    @Schema(description = "旅行天数", example = "3", minimum = "1", maximum = "30")
    @NotNull(message = "天数不能为空")
    @Min(value = 1, message = "天数不能为小于1")
    @Max(value = 30, message = "天数不能为大于30")
    private Integer days;
    @Schema(description = "总预算（元）", example = "3000", minimum = "100")
    @NotNull(message = "预算不能为空")
    @DecimalMin(value = "100", message = "预算不能小于100")
    private Double budget;
}
