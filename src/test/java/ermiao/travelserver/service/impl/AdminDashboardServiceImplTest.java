package ermiao.travelserver.service.impl;

import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.LlmCallLogMapper;
import ermiao.travelserver.mapper.SysUserMapper;
import ermiao.travelserver.mapper.TravelPlanMapper;
import ermiao.travelserver.response.DashboardResponse;
import ermiao.travelserver.response.HotCityResponse;
import ermiao.travelserver.security.AdminGuard;
import ermiao.travelserver.support.MybatisPlusTestSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminDashboardServiceImplTest {

    @Mock
    private AdminGuard adminGuard;
    @Mock
    private SysUserMapper userMapper;
    @Mock
    private TravelPlanMapper planMapper;
    @Mock
    private LlmCallLogMapper llmCallLogMapper;

    private AdminDashboardServiceImpl dashboardService;

    @BeforeAll
    static void initTableInfo() {
        MybatisPlusTestSupport.initTableInfo(
                ermiao.travelserver.entity.SysUser.class,
                ermiao.travelserver.entity.TravelPlan.class);
    }

    @BeforeEach
    void setUp() {
        dashboardService = new AdminDashboardServiceImpl(adminGuard, userMapper, planMapper, llmCallLogMapper);
    }

    @Test
    void getDashboard_nonAdmin_shouldPropagateForbidden() {
        doThrow(new BusinessException(ErrorCode.FORBIDDEN)).when(adminGuard).requireAdmin(1L);

        assertThatThrownBy(() -> dashboardService.getDashboard(1L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    void getDashboard_shouldAggregateStats() {
        when(userMapper.selectCount(any())).thenReturn(100L, 5L);
        when(planMapper.selectCount(any())).thenReturn(50L, 3L);

        LlmCallLogMapper.CallStats today = new LlmCallLogMapper.CallStats();
        today.setCallCount(8L);
        today.setSuccessCount(6L);
        today.setPromptTokens(100L);
        today.setCompletionTokens(50L);
        LlmCallLogMapper.CallStats total = new LlmCallLogMapper.CallStats();
        total.setCallCount(20L);
        total.setSuccessCount(15L);
        total.setPromptTokens(300L);
        total.setCompletionTokens(200L);
        when(llmCallLogMapper.selectStatsSince(any())).thenReturn(today);
        when(llmCallLogMapper.selectTotalStats()).thenReturn(total);

        HotCityResponse hot = new HotCityResponse();
        hot.setCity("杭州");
        hot.setPlanCount(12L);
        when(planMapper.selectHotCities(5)).thenReturn(List.of(hot));

        DashboardResponse response = dashboardService.getDashboard(1L);

        assertThat(response.getTotalUsers()).isEqualTo(100L);
        assertThat(response.getTodayNewUsers()).isEqualTo(5L);
        assertThat(response.getTotalPlans()).isEqualTo(50L);
        assertThat(response.getTodayPlanCount()).isEqualTo(3L);
        assertThat(response.getTodayLlmCallCount()).isEqualTo(8L);
        assertThat(response.getTodayLlmSuccessCount()).isEqualTo(6L);
        assertThat(response.getTodayLlmSuccessRate()).isEqualTo(75.0);
        assertThat(response.getTodayPromptTokens()).isEqualTo(100L);
        assertThat(response.getTodayCompletionTokens()).isEqualTo(50L);
        assertThat(response.getTodayTotalTokens()).isEqualTo(150L);
        assertThat(response.getTotalLlmCallCount()).isEqualTo(20L);
        assertThat(response.getTotalTokens()).isEqualTo(500L);
        assertThat(response.getHotCities()).extracting(HotCityResponse::getCity).containsExactly("杭州");
    }

    @Test
    void getDashboard_nullStatsAndHotCities_shouldReturnZeros() {
        when(userMapper.selectCount(any())).thenReturn(0L, 0L);
        when(planMapper.selectCount(any())).thenReturn(0L, 0L);
        when(llmCallLogMapper.selectStatsSince(any())).thenReturn(null);
        when(llmCallLogMapper.selectTotalStats()).thenReturn(null);
        when(planMapper.selectHotCities(5)).thenReturn(null);

        DashboardResponse response = dashboardService.getDashboard(1L);

        assertThat(response.getTodayLlmCallCount()).isZero();
        assertThat(response.getTodayLlmSuccessRate()).isZero();
        assertThat(response.getTodayTotalTokens()).isZero();
        assertThat(response.getTotalTokens()).isZero();
        assertThat(response.getHotCities()).isEmpty();
    }

    @Test
    void getDashboard_partialNullFieldsInStats_shouldTreatAsZero() {
        when(userMapper.selectCount(any())).thenReturn(1L, 0L);
        when(planMapper.selectCount(any())).thenReturn(1L, 0L);
        LlmCallLogMapper.CallStats today = new LlmCallLogMapper.CallStats();
        today.setCallCount(null);
        when(llmCallLogMapper.selectStatsSince(any())).thenReturn(today);
        when(llmCallLogMapper.selectTotalStats()).thenReturn(new LlmCallLogMapper.CallStats());
        when(planMapper.selectHotCities(5)).thenReturn(List.of());

        DashboardResponse response = dashboardService.getDashboard(1L);

        assertThat(response.getTodayLlmCallCount()).isZero();
        assertThat(response.getTodayLlmSuccessRate()).isZero();
        assertThat(response.getTotalTokens()).isZero();
    }
}
