package ermiao.travelserver.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.common.TravelPlanStatus;
import ermiao.travelserver.entity.TravelPlan;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.TravelPlanMapper;
import ermiao.travelserver.response.PageResponse;
import ermiao.travelserver.response.TravelPlanDetailResponse;
import ermiao.travelserver.response.TravelPlanSummaryResponse;
import ermiao.travelserver.response.TravelRecommend;
import ermiao.travelserver.support.MybatisPlusTestSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TravelPlanServiceImplTest {

    @Mock
    private TravelPlanMapper planMapper;

    private ObjectMapper objectMapper;
    private TravelPlanServiceImpl planService;

    @BeforeAll
    static void initTableInfo() {
        MybatisPlusTestSupport.initTableInfo(TravelPlan.class);
    }

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        planService = new TravelPlanServiceImpl(planMapper, objectMapper);
    }

    @Test
    void saveGenerated_shouldUseRequestFieldsAndSerializeContent() {
        TravelRecommend content = recommend();
        when(planMapper.insert(any(TravelPlan.class))).thenAnswer(invocation -> {
            TravelPlan plan = invocation.getArgument(0);
            plan.setId(9L);
            return 1;
        });

        TravelPlanDetailResponse response = planService.saveGenerated(
                3L, "  杭州 ", 3, new BigDecimal("3000"), content);

        ArgumentCaptor<TravelPlan> captor = ArgumentCaptor.forClass(TravelPlan.class);
        verify(planMapper).insert(captor.capture());
        TravelPlan saved = captor.getValue();
        assertThat(saved.getUserId()).isEqualTo(3L);
        assertThat(saved.getCity()).isEqualTo("杭州");
        assertThat(saved.getDays()).isEqualTo(3);
        assertThat(saved.getBudget()).isEqualByComparingTo("3000");
        assertThat(saved.getTitle()).isEqualTo("杭州3日游");
        assertThat(saved.getStatus()).isEqualTo(TravelPlanStatus.ACTIVE.name());
        assertThat(saved.getDeleted()).isZero();
        assertThat(saved.getContentJson()).contains("西湖");

        assertThat(response.getId()).isEqualTo(9L);
        assertThat(response.getContent().getCity()).isEqualTo("杭州");
    }

    @Test
    void saveGenerated_serializationFailure_shouldThrowInternalError() throws Exception {
        ObjectMapper failingMapper = mock(ObjectMapper.class);
        when(failingMapper.writeValueAsString(any())).thenThrow(new JsonProcessingException("bad") {
        });
        TravelPlanServiceImpl service = new TravelPlanServiceImpl(planMapper, failingMapper);

        assertThatThrownBy(() -> service.saveGenerated(1L, "杭州", 3, BigDecimal.TEN, recommend()))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INTERNAL_ERROR);
        verify(planMapper, never()).insert(any(TravelPlan.class));
    }

    @Test
    void pageByUser_invalidParams_shouldThrowParamError() {
        assertThatThrownBy(() -> planService.pageByUser(1L, 0, 10))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PARAM_ERROR);
        assertThatThrownBy(() -> planService.pageByUser(1L, 1, 0))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PARAM_ERROR);
        assertThatThrownBy(() -> planService.pageByUser(1L, 1, 51))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PARAM_ERROR);
        verify(planMapper, never()).selectPage(any(), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void pageByUser_shouldMapPageResult() {
        Page<TravelPlan> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(plan(5L, 1L, "杭州", "{\"city\":\"杭州\"}")));
        doReturn(page).when(planMapper).selectPage(any(), any());

        PageResponse<TravelPlanSummaryResponse> response = planService.pageByUser(1L, 1, 10);

        assertThat(response.getPage()).isEqualTo(1);
        assertThat(response.getSize()).isEqualTo(10);
        assertThat(response.getTotal()).isEqualTo(1);
        assertThat(response.getPages()).isEqualTo(1);
        assertThat(response.getRecords()).extracting(TravelPlanSummaryResponse::getCity).containsExactly("杭州");
    }

    @Test
    void getOwned_notFound_shouldThrowPlanNotFound() {
        when(planMapper.selectOne(any())).thenReturn(null);

        assertThatThrownBy(() -> planService.getOwned(1L, 99L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PLAN_NOT_FOUND);
    }

    @Test
    void getOwned_success_shouldParseContent() {
        TravelPlan plan = plan(5L, 1L, "杭州", "{\"city\":\"杭州\",\"days\":3,\"dailyItinerary\":[{\"day\":1}]}");
        when(planMapper.selectOne(any())).thenReturn(plan);

        TravelPlanDetailResponse response = planService.getOwned(1L, 5L);

        assertThat(response.getId()).isEqualTo(5L);
        assertThat(response.getTitle()).isEqualTo("杭州3日游");
        assertThat(response.getContent().getDailyItinerary()).hasSize(1);
    }

    @Test
    void getOwned_invalidContentJson_shouldThrowInternalError() {
        when(planMapper.selectOne(any())).thenReturn(plan(5L, 1L, "杭州", "not-json"));

        assertThatThrownBy(() -> planService.getOwned(1L, 5L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INTERNAL_ERROR);
    }

    @Test
    void deleteOwned_noRowsAffected_shouldThrowPlanNotFound() {
        when(planMapper.delete(any())).thenReturn(0);

        assertThatThrownBy(() -> planService.deleteOwned(1L, 5L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PLAN_NOT_FOUND);
    }

    @Test
    void deleteOwned_success() {
        when(planMapper.delete(any())).thenReturn(1);

        planService.deleteOwned(1L, 5L);

        verify(planMapper).delete(any());
    }

    private static TravelRecommend recommend() {
        TravelRecommend content = new TravelRecommend();
        content.setCity("杭州");
        content.setDays(3);
        content.setTotalBudget(new BigDecimal("3000"));
        TravelRecommend.DailyItinerary day = new TravelRecommend.DailyItinerary();
        day.setDay(1);
        TravelRecommend.Timeslot morning = new TravelRecommend.Timeslot();
        morning.setSpot("西湖");
        day.setMorning(morning);
        content.setDailyItinerary(List.of(day));
        return content;
    }

    private static TravelPlan plan(Long id, Long userId, String city, String contentJson) {
        TravelPlan plan = new TravelPlan();
        plan.setId(id);
        plan.setUserId(userId);
        plan.setCity(city);
        plan.setTitle(city + "3日游");
        plan.setDays(3);
        plan.setBudget(new BigDecimal("3000"));
        plan.setContentJson(contentJson);
        plan.setStatus(TravelPlanStatus.ACTIVE.name());
        return plan;
    }
}
