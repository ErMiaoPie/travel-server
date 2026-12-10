package ermiao.travelserver.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

@Schema(description = "旅行规划请求")
@Data
public class TravelRequest {
    @Schema(description = "目的地城市", example = "杭州")
    @NotBlank(message = "城市不能为空")
    @Size(max = 20, message = "城市长度不能超过20个字符")
    private String city;
    @Schema(description = "旅行天数", example = "3", minimum = "1", maximum = "30")
    @NotNull(message = "天数不能为空")
    @Min(value = 1, message = "天数不能小于1")
    @Max(value = 30, message = "天数不能大于30")
    private Integer days;
    @Schema(description = "总预算（元）", example = "3000", minimum = "100")
    @NotNull(message = "预算不能为空")
    @DecimalMin(value = "100", message = "预算不能小于100")
    @Digits(integer = 8, fraction = 2, message = "预算格式不正确")
    private BigDecimal budget;
}
