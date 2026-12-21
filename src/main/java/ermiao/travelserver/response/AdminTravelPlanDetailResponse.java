package ermiao.travelserver.response;

import ermiao.travelserver.entity.TravelPlan;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 管理端行程详情：包含所属用户信息和解析后的行程内容。
 */
@Schema(description = "管理端行程详情")
@Data
public class AdminTravelPlanDetailResponse {

    private Long id;
    private Long userId;
    private String username;
    private String title;
    private String city;
    private Integer days;
    private BigDecimal budget;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private TravelRecommend content;

    public static AdminTravelPlanDetailResponse from(TravelPlan plan, String username, TravelRecommend content) {
        AdminTravelPlanDetailResponse response = new AdminTravelPlanDetailResponse();
        response.setId(plan.getId());
        response.setUserId(plan.getUserId());
        response.setUsername(username);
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
