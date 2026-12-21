package ermiao.travelserver.service;

import ermiao.travelserver.response.AdminTravelPlanDetailResponse;
import ermiao.travelserver.response.AdminTravelPlanResponse;
import ermiao.travelserver.response.PageResponse;

/**
 * 管理端行程管理：可查看/删除全部用户的行程（不提供编辑，行程为不可变快照）。
 */
public interface AdminPlanService {

    PageResponse<AdminTravelPlanResponse> pagePlans(Long operatorId, long page, long size,
                                                    String keyword, Long userId);

    AdminTravelPlanDetailResponse getPlan(Long operatorId, Long planId);

    void deletePlan(Long operatorId, Long planId);
}
