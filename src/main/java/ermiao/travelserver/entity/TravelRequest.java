package ermiao.travelserver.entity;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class TravelRequest {
    @NotNull(message = "城市不能为空")
    private String city;
    @NotNull(message = "天数不能为空")
    @Min(value = 1, message = "天数不能为小于1")
    @Max(value = 30, message = "天数不能为大于30")
    private Integer days;
    @NotNull(message = "预算不能为空")
    @DecimalMin(value = "100", message = "预算不能小于100")
    private Double budget;
}
