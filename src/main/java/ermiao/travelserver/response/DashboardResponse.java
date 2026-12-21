package ermiao.travelserver.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 管理端数据看板。
 */
@Schema(description = "管理端数据看板")
@Data
public class DashboardResponse {

    @Schema(description = "用户总数")
    private Long totalUsers;

    @Schema(description = "今日新增用户数")
    private Long todayNewUsers;

    @Schema(description = "行程总数")
    private Long totalPlans;

    @Schema(description = "今日生成行程数")
    private Long todayPlanCount;

    @Schema(description = "今日 LLM 调用次数")
    private Long todayLlmCallCount;

    @Schema(description = "今日 LLM 调用成功次数")
    private Long todayLlmSuccessCount;

    @Schema(description = "今日 LLM 调用成功率（百分比，保留两位小数）")
    private Double todayLlmSuccessRate;

    @Schema(description = "今日输入 token 消耗")
    private Long todayPromptTokens;

    @Schema(description = "今日输出 token 消耗")
    private Long todayCompletionTokens;

    @Schema(description = "今日 token 总消耗")
    private Long todayTotalTokens;

    @Schema(description = "累计 LLM 调用次数")
    private Long totalLlmCallCount;

    @Schema(description = "累计输入 token 消耗")
    private Long totalPromptTokens;

    @Schema(description = "累计输出 token 消耗")
    private Long totalCompletionTokens;

    @Schema(description = "累计 token 总消耗")
    private Long totalTokens;

    @Schema(description = "热门城市 TOP5（按行程生成量）")
    private List<HotCityResponse> hotCities;
}
