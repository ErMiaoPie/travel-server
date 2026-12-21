package ermiao.travelserver.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import ermiao.travelserver.entity.SysUser;
import ermiao.travelserver.entity.TravelPlan;
import ermiao.travelserver.mapper.LlmCallLogMapper;
import ermiao.travelserver.mapper.SysUserMapper;
import ermiao.travelserver.mapper.TravelPlanMapper;
import ermiao.travelserver.response.DashboardResponse;
import ermiao.travelserver.response.HotCityResponse;
import ermiao.travelserver.security.AdminGuard;
import ermiao.travelserver.service.AdminDashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminDashboardServiceImpl implements AdminDashboardService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final int HOT_CITY_LIMIT = 5;

    private final AdminGuard adminGuard;
    private final SysUserMapper userMapper;
    private final TravelPlanMapper planMapper;
    private final LlmCallLogMapper llmCallLogMapper;

    @Override
    public DashboardResponse getDashboard(Long operatorId) {
        adminGuard.requireAdmin(operatorId);
        LocalDateTime todayStart = LocalDate.now(ZONE).atStartOfDay();

        DashboardResponse response = new DashboardResponse();
        response.setTotalUsers(userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()));
        response.setTodayNewUsers(userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .ge(SysUser::getCreatedAt, todayStart)));
        response.setTotalPlans(planMapper.selectCount(Wrappers.<TravelPlan>lambdaQuery()));
        response.setTodayPlanCount(planMapper.selectCount(Wrappers.<TravelPlan>lambdaQuery()
                .ge(TravelPlan::getCreatedAt, todayStart)));

        LlmCallLogMapper.CallStats todayStats = llmCallLogMapper.selectStatsSince(todayStart);
        LlmCallLogMapper.CallStats totalStats = llmCallLogMapper.selectTotalStats();

        long todayCalls = valueOrZero(todayStats == null ? null : todayStats.getCallCount());
        long todaySuccess = valueOrZero(todayStats == null ? null : todayStats.getSuccessCount());
        long todayPrompt = valueOrZero(todayStats == null ? null : todayStats.getPromptTokens());
        long todayCompletion = valueOrZero(todayStats == null ? null : todayStats.getCompletionTokens());
        response.setTodayLlmCallCount(todayCalls);
        response.setTodayLlmSuccessCount(todaySuccess);
        response.setTodayLlmSuccessRate(todayCalls == 0
                ? 0.0
                : Math.round(todaySuccess * 10000.0 / todayCalls) / 100.0);
        response.setTodayPromptTokens(todayPrompt);
        response.setTodayCompletionTokens(todayCompletion);
        response.setTodayTotalTokens(todayPrompt + todayCompletion);

        long totalCalls = valueOrZero(totalStats == null ? null : totalStats.getCallCount());
        long totalPrompt = valueOrZero(totalStats == null ? null : totalStats.getPromptTokens());
        long totalCompletion = valueOrZero(totalStats == null ? null : totalStats.getCompletionTokens());
        response.setTotalLlmCallCount(totalCalls);
        response.setTotalPromptTokens(totalPrompt);
        response.setTotalCompletionTokens(totalCompletion);
        response.setTotalTokens(totalPrompt + totalCompletion);

        List<HotCityResponse> hotCities = planMapper.selectHotCities(HOT_CITY_LIMIT);
        response.setHotCities(hotCities == null ? List.of() : hotCities);
        return response;
    }

    private long valueOrZero(Long value) {
        return value == null ? 0L : value;
    }
}
