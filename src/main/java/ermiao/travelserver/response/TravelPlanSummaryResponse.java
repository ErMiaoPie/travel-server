package ermiao.travelserver.response;

import ermiao.travelserver.entity.TravelPlan;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 行程列表项：不返回体积较大的 contentJson。
 */
@Schema(description = "行程列表项")
@Data
public class TravelPlanSummaryResponse {

    @Schema(description = "行程 ID")
    private Long id;

    @Schema(description = "行程标题")
    private String title;

    @Schema(description = "目的地城市")
    private String city;

    @Schema(description = "旅行天数")
    private Integer days;

    @Schema(description = "总预算")
    private BigDecimal budget;

    @Schema(description = "状态：ACTIVE / ARCHIVED")
    private String status;

    @Schema(description = "创建时间")
    private LocalDateTime createdAt;

    public static TravelPlanSummaryResponse from(TravelPlan plan) {
        TravelPlanSummaryResponse response = new TravelPlanSummaryResponse();
        response.setId(plan.getId());
        response.setTitle(plan.getTitle());
        response.setCity(plan.getCity());
        response.setDays(plan.getDays());
        response.setBudget(plan.getBudget());
        response.setStatus(plan.getStatus());
        response.setCreatedAt(plan.getCreatedAt());
        return response;
    }
}
