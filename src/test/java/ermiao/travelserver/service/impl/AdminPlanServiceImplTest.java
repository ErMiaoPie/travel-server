package ermiao.travelserver.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.entity.SysUser;
import ermiao.travelserver.entity.TravelPlan;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.SysUserMapper;
import ermiao.travelserver.mapper.TravelPlanMapper;
import ermiao.travelserver.response.AdminTravelPlanDetailResponse;
import ermiao.travelserver.response.AdminTravelPlanResponse;
import ermiao.travelserver.response.PageResponse;
import ermiao.travelserver.security.AdminGuard;
import ermiao.travelserver.support.MybatisPlusTestSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminPlanServiceImplTest {

    @Mock
    private AdminGuard adminGuard;
    @Mock
    private TravelPlanMapper planMapper;
    @Mock
    private SysUserMapper userMapper;

    private AdminPlanServiceImpl adminPlanService;

    @BeforeAll
    static void initTableInfo() {
        MybatisPlusTestSupport.initTableInfo(TravelPlan.class, SysUser.class);
    }

    @BeforeEach
    void setUp() {
        adminPlanService = new AdminPlanServiceImpl(adminGuard, planMapper, userMapper, new ObjectMapper());
    }

    @Test
    void pagePlans_invalidPaging_shouldThrowParamError() {
        assertThatThrownBy(() -> adminPlanService.pagePlans(1L, 0, 10, null, null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PARAM_ERROR);
        assertThatThrownBy(() -> adminPlanService.pagePlans(1L, 1, 51, null, null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PARAM_ERROR);
    }

    @Test
    @SuppressWarnings("unchecked")
    void pagePlans_emptyPage_shouldSkipUserLookup() {
        Page<TravelPlan> page = new Page<>(1, 10, 0);
        page.setRecords(List.of());
        doReturn(page).when(planMapper).selectPage(any(), any());

        PageResponse<AdminTravelPlanResponse> response =
                adminPlanService.pagePlans(1L, 1, 10, null, null);

        assertThat(response.getRecords()).isEmpty();
        verify(userMapper, never()).selectBatchIds(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void pagePlans_shouldAttachUsernames() {
        Page<TravelPlan> page = new Page<>(1, 10, 2);
        page.setRecords(List.of(plan(1L, 10L, "杭州"), plan(2L, 20L, "成都")));
        doReturn(page).when(planMapper).selectPage(any(), any());
        SysUser alice = new SysUser();
        alice.setId(10L);
        alice.setUsername("alice");
        when(userMapper.selectBatchIds(any())).thenReturn(List.of(alice));

        PageResponse<AdminTravelPlanResponse> response =
                adminPlanService.pagePlans(1L, 1, 10, " 杭 ", 10L);

        assertThat(response.getRecords()).hasSize(2);
        assertThat(response.getRecords().get(0).getUsername()).isEqualTo("alice");
        assertThat(response.getRecords().get(1).getUsername()).isNull();
    }

    @Test
    void getPlan_notFound_shouldThrowPlanNotFound() {
        when(planMapper.selectById(99L)).thenReturn(null);

        assertThatThrownBy(() -> adminPlanService.getPlan(1L, 99L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PLAN_NOT_FOUND);
    }

    @Test
    void getPlan_success_shouldIncludeUsernameAndContent() {
        TravelPlan plan = plan(5L, 10L, "杭州");
        plan.setContentJson("{\"city\":\"杭州\",\"dailyItinerary\":[{\"day\":1}]}");
        when(planMapper.selectById(5L)).thenReturn(plan);
        SysUser alice = new SysUser();
        alice.setId(10L);
        alice.setUsername("alice");
        when(userMapper.selectById(10L)).thenReturn(alice);

        AdminTravelPlanDetailResponse response = adminPlanService.getPlan(1L, 5L);

        assertThat(response.getUsername()).isEqualTo("alice");
        assertThat(response.getContent().getCity()).isEqualTo("杭州");
    }

    @Test
    void getPlan_userMissingAndContentInvalid_shouldThrowInternalError() {
        TravelPlan plan = plan(5L, 10L, "杭州");
        plan.setContentJson("not-json");
        when(planMapper.selectById(5L)).thenReturn(plan);
        when(userMapper.selectById(10L)).thenReturn(null);

        assertThatThrownBy(() -> adminPlanService.getPlan(1L, 5L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INTERNAL_ERROR);
    }

    @Test
    void getPlan_nullUserId_shouldSkipUserLookup() {
        TravelPlan plan = plan(5L, null, "杭州");
        plan.setContentJson("{\"city\":\"杭州\"}");
        when(planMapper.selectById(5L)).thenReturn(plan);

        AdminTravelPlanDetailResponse response = adminPlanService.getPlan(1L, 5L);

        assertThat(response.getUsername()).isNull();
        verify(userMapper, never()).selectById(any());
    }

    @Test
    void deletePlan_noRows_shouldThrowPlanNotFound() {
        when(planMapper.deleteById(5L)).thenReturn(0);

        assertThatThrownBy(() -> adminPlanService.deletePlan(1L, 5L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PLAN_NOT_FOUND);
    }

    @Test
    void deletePlan_success() {
        when(planMapper.deleteById(5L)).thenReturn(1);

        adminPlanService.deletePlan(1L, 5L);

        verify(planMapper).deleteById(5L);
    }

    private static TravelPlan plan(Long id, Long userId, String city) {
        TravelPlan plan = new TravelPlan();
        plan.setId(id);
        plan.setUserId(userId);
        plan.setCity(city);
        plan.setTitle(city + "3日游");
        plan.setDays(3);
        plan.setBudget(new BigDecimal("3000"));
        plan.setStatus("ACTIVE");
        return plan;
    }
}
