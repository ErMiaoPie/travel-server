package ermiao.travelserver.service;

import ermiao.travelserver.response.PageResponse;
import ermiao.travelserver.response.TravelPlanDetailResponse;
import ermiao.travelserver.response.TravelPlanSummaryResponse;
import ermiao.travelserver.response.TravelRecommend;

import java.math.BigDecimal;

/**
 * 行程持久化与查询。所有方法都必须以 userId 做数据隔离。
 */
public interface TravelPlanService {

    /**
     * 保存 LLM 生成的行程，并返回包含 planId 的详情。
     */
    TravelPlanDetailResponse saveGenerated(Long userId, String city, Integer days,
                                           BigDecimal budget, TravelRecommend content);

    PageResponse<TravelPlanSummaryResponse> pageByUser(Long userId, long page, long size);

    TravelPlanDetailResponse getOwned(Long userId, Long planId);

    void deleteOwned(Long userId, Long planId);
}
