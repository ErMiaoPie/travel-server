package ermiao.travelserver.response;

import ermiao.travelserver.entity.TravelPlan;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 管理端行程列表项：包含所属用户信息。
 */
@Schema(description = "管理端行程列表项")
@Data
public class AdminTravelPlanResponse {

    private Long id;
    private Long userId;
    private String username;
    private String title;
    private String city;
    private Integer days;
    private BigDecimal budget;
    private String status;
    private LocalDateTime createdAt;

    public static AdminTravelPlanResponse from(TravelPlan plan, String username) {
        AdminTravelPlanResponse response = new AdminTravelPlanResponse();
        response.setId(plan.getId());
        response.setUserId(plan.getUserId());
        response.setUsername(username);
        response.setTitle(plan.getTitle());
        response.setCity(plan.getCity());
        response.setDays(plan.getDays());
        response.setBudget(plan.getBudget());
        response.setStatus(plan.getStatus());
        response.setCreatedAt(plan.getCreatedAt());
        return response;
    }
}
