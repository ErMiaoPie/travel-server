package ermiao.travelserver.response;

import ermiao.travelserver.entity.TravelPlan;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 行程详情：content 为解析后的结构化行程，前端无需再解析 JSON 字符串。
 */
@Schema(description = "行程详情")
@Data
public class TravelPlanDetailResponse {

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

    @Schema(description = "更新时间")
    private LocalDateTime updatedAt;

    @Schema(description = "行程内容")
    private TravelRecommend content;

    public static TravelPlanDetailResponse from(TravelPlan plan, TravelRecommend content) {
        TravelPlanDetailResponse response = new TravelPlanDetailResponse();
        response.setId(plan.getId());
        response.setTitle(plan.getTitle());
        response.setCity(plan.getCity());
        response.setDays(plan.getDays());
        response.setBudget(plan.getBudget());
        response.setStatus(plan.getStatus());
        response.setCreatedAt(plan.getCreatedAt());
        response.setUpdatedAt(plan.getUpdatedAt());
        response.setContent(content);
        return response;
    }
}
