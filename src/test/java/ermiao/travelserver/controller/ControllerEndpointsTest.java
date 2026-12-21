package ermiao.travelserver.controller;

import ermiao.travelserver.exception.GlobalExceptionHandler;
import ermiao.travelserver.response.AdminTravelPlanDetailResponse;
import ermiao.travelserver.response.ChatMessageResponse;
import ermiao.travelserver.response.ChatSessionResponse;
import ermiao.travelserver.response.DashboardResponse;
import ermiao.travelserver.response.FootprintResponse;
import ermiao.travelserver.response.PageResponse;
import ermiao.travelserver.response.TravelPlanDetailResponse;
import ermiao.travelserver.response.UserInfoResponse;
import ermiao.travelserver.response.UserStatsResponse;
import ermiao.travelserver.security.LoginUser;
import ermiao.travelserver.service.AdminCityService;
import ermiao.travelserver.service.AdminDashboardService;
import ermiao.travelserver.service.AdminPlanService;
import ermiao.travelserver.service.AdminUserService;
import ermiao.travelserver.service.ChatHistoryService;
import ermiao.travelserver.service.CityService;
import ermiao.travelserver.service.FootprintService;
import ermiao.travelserver.service.TravelPlanService;
import ermiao.travelserver.service.TravelService;
import ermiao.travelserver.service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 其余 Controller 的 MockMvc 测试：覆盖路由映射、默认参数与 @AuthenticationPrincipal 传递。
 */
class ControllerEndpointsTest {

    private TravelPlanService travelPlanService;
    private ChatHistoryService chatHistoryService;
    private FootprintService footprintService;
    private TravelService travelService;
    private UserService userService;
    private CityService cityService;
    private AdminUserService adminUserService;
    private AdminPlanService adminPlanService;
    private AdminDashboardService adminDashboardService;
    private AdminCityService adminCityService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        travelPlanService = Mockito.mock(TravelPlanService.class);
        chatHistoryService = Mockito.mock(ChatHistoryService.class);
        footprintService = Mockito.mock(FootprintService.class);
        travelService = Mockito.mock(TravelService.class);
        userService = Mockito.mock(UserService.class);
        cityService = Mockito.mock(CityService.class);
        adminUserService = Mockito.mock(AdminUserService.class);
        adminPlanService = Mockito.mock(AdminPlanService.class);
        adminDashboardService = Mockito.mock(AdminDashboardService.class);
        adminCityService = Mockito.mock(AdminCityService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new TravelPlanController(travelPlanService),
                        new ChatSessionController(chatHistoryService),
                        new FootprintController(footprintService),
                        new RecommendController(travelService),
                        new UserController(userService),
                        new CityController(cityService),
                        new AdminUserController(adminUserService),
                        new AdminPlanController(adminPlanService),
                        new AdminDashboardController(adminDashboardService),
                        new AdminCityController(adminCityService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
        LoginUser admin = new LoginUser(1L, "admin", "ADMIN");
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                admin, null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void travelPlanEndpoints_shouldUseCurrentUser() throws Exception {
        when(travelPlanService.pageByUser(1L, 1, 10))
                .thenReturn(PageResponse.of(1, 10, 0, List.of()));
        TravelPlanDetailResponse detail = new TravelPlanDetailResponse();
        detail.setId(5L);
        detail.setCity("杭州");
        when(travelPlanService.getOwned(1L, 5L)).thenReturn(detail);

        mockMvc.perform(get("/api/travel/plans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1));
        mockMvc.perform(get("/api/travel/plans/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.city").value("杭州"));
        mockMvc.perform(delete("/api/travel/plans/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(travelPlanService).pageByUser(1L, 1, 10);
        verify(travelPlanService).getOwned(1L, 5L);
        verify(travelPlanService).deleteOwned(1L, 5L);
    }

    @Test
    void travelPlanPage_customParams_shouldBePassedThrough() throws Exception {
        when(travelPlanService.pageByUser(1L, 2, 20))
                .thenReturn(PageResponse.of(2, 20, 0, List.of()));

        mockMvc.perform(get("/api/travel/plans").param("page", "2").param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(2));

        verify(travelPlanService).pageByUser(1L, 2, 20);
    }

    @Test
    void chatSessionEndpoints_shouldUseCurrentUser() throws Exception {
        when(chatHistoryService.pageSessions(1L, 1, 20))
                .thenReturn(PageResponse.of(1, 20, 1, List.of(new ChatSessionResponse())));
        ChatMessageResponse message = new ChatMessageResponse();
        message.setRole("USER");
        message.setContent("你好");
        when(chatHistoryService.listMessages(1L, 8L)).thenReturn(List.of(message));

        mockMvc.perform(get("/api/chat/sessions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));
        mockMvc.perform(get("/api/chat/sessions/8/messages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].content").value("你好"));
        mockMvc.perform(delete("/api/chat/sessions/8"))
                .andExpect(status().isOk());

        verify(chatHistoryService).pageSessions(1L, 1, 20);
        verify(chatHistoryService).listMessages(1L, 8L);
        verify(chatHistoryService).deleteSession(1L, 8L);
    }

    @Test
    void footprintEndpoints_shouldUseCurrentUser() throws Exception {
        FootprintResponse footprint = new FootprintResponse();
        footprint.setCityId(10L);
        footprint.setCityName("杭州");
        when(footprintService.listFootprints(1L)).thenReturn(List.of(footprint));
        when(footprintService.checkIn(1L, 10L)).thenReturn(footprint);

        mockMvc.perform(get("/api/users/me/footprints"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].cityName").value("杭州"));
        mockMvc.perform(post("/api/users/me/footprints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cityId\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cityId").value(10));
        mockMvc.perform(delete("/api/users/me/footprints/10"))
                .andExpect(status().isOk());

        verify(footprintService).listFootprints(1L);
        verify(footprintService).checkIn(1L, 10L);
        verify(footprintService).remove(1L, 10L);
    }

    @Test
    void footprint_checkInMissingCityId_returns400() throws Exception {
        mockMvc.perform(post("/api/users/me/footprints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void recommendEndpoint_shouldDelegateToTravelService() throws Exception {
        TravelPlanDetailResponse detail = new TravelPlanDetailResponse();
        detail.setId(9L);
        when(travelService.recommend(eq(1L), eq("杭州"), eq(3), any(BigDecimal.class)))
                .thenReturn(detail);

        mockMvc.perform(post("/api/travel/recommend")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"city\":\"杭州\",\"days\":3,\"budget\":3000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(9));

        verify(travelService).recommend(eq(1L), eq("杭州"), eq(3), any(BigDecimal.class));
    }

    @Test
    void recommendEndpoint_invalidDays_returns400() throws Exception {
        mockMvc.perform(post("/api/travel/recommend")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"city\":\"杭州\",\"days\":0,\"budget\":50}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void userEndpoints_shouldDelegateToUserService() throws Exception {
        UserInfoResponse info = new UserInfoResponse();
        info.setId(1L);
        info.setUsername("admin");
        when(userService.getCurrentUser(1L)).thenReturn(info);
        when(userService.updateProfile(eq(1L), any())).thenReturn(info);
        UserStatsResponse stats = new UserStatsResponse();
        stats.setLevel(3);
        stats.setLevelTitle("城市漫游者");
        when(userService.getStats(1L)).thenReturn(stats);

        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("admin"));
        mockMvc.perform(put("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"新昵称\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("admin"));
        mockMvc.perform(get("/api/users/me/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.levelTitle").value("城市漫游者"));

        verify(userService).getCurrentUser(1L);
        verify(userService).updateProfile(eq(1L), any());
        verify(userService).getStats(1L);
    }

    @Test
    void cityHotEndpoint_shouldReturnHotCities() throws Exception {
        when(cityService.listHotCities()).thenReturn(List.of());

        mockMvc.perform(get("/api/cities/hot"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(cityService).listHotCities();
    }

    @Test
    void adminUserEndpoints_shouldDelegateWithOperatorId() throws Exception {
        when(adminUserService.pageUsers(1L, 1, 10, null, null, null))
                .thenReturn(PageResponse.of(1, 10, 0, List.of()));
        UserInfoResponse info = new UserInfoResponse();
        info.setId(5L);
        info.setStatus("DISABLED");
        when(adminUserService.updateUserStatus(1L, 5L, "DISABLED")).thenReturn(info);
        when(adminUserService.updateUserRole(1L, 5L, "ADMIN")).thenReturn(info);

        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/admin/users/5/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISABLED"));
        mockMvc.perform(put("/api/admin/users/5/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk());

        verify(adminUserService).pageUsers(1L, 1, 10, null, null, null);
        verify(adminUserService).updateUserStatus(1L, 5L, "DISABLED");
        verify(adminUserService).updateUserRole(1L, 5L, "ADMIN");
    }

    @Test
    void adminPlanEndpoints_shouldDelegateWithOperatorId() throws Exception {
        when(adminPlanService.pagePlans(1L, 1, 10, "杭州", 2L))
                .thenReturn(PageResponse.of(1, 10, 0, List.of()));
        AdminTravelPlanDetailResponse detail = new AdminTravelPlanDetailResponse();
        detail.setId(5L);
        detail.setUsername("alice");
        when(adminPlanService.getPlan(1L, 5L)).thenReturn(detail);

        mockMvc.perform(get("/api/admin/plans")
                        .param("keyword", "杭州")
                        .param("userId", "2"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/plans/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("alice"));
        mockMvc.perform(delete("/api/admin/plans/5"))
                .andExpect(status().isOk());

        verify(adminPlanService).pagePlans(1L, 1, 10, "杭州", 2L);
        verify(adminPlanService).getPlan(1L, 5L);
        verify(adminPlanService).deletePlan(1L, 5L);
    }

    @Test
    void adminPlan_pathVariableTypeMismatch_returns400() throws Exception {
        mockMvc.perform(get("/api/admin/plans/not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("参数格式错误: id"));
    }

    @Test
    void adminDashboardEndpoint_shouldDelegateWithOperatorId() throws Exception {
        DashboardResponse dashboard = new DashboardResponse();
        dashboard.setTotalUsers(10L);
        dashboard.setHotCities(List.of());
        when(adminDashboardService.getDashboard(1L)).thenReturn(dashboard);

        mockMvc.perform(get("/api/admin/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalUsers").value(10));

        verify(adminDashboardService).getDashboard(1L);
    }

    @Test
    void adminCityPageAndDelete_shouldDelegateWithOperatorId() throws Exception {
        when(adminCityService.pageCities(1L, 1, 10, null, null))
                .thenReturn(PageResponse.of(1, 10, 0, List.of()));

        mockMvc.perform(get("/api/admin/cities"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/admin/cities/5"))
                .andExpect(status().isOk());

        verify(adminCityService).pageCities(1L, 1, 10, null, null);
        verify(adminCityService).deleteCity(1L, 5L);
    }
}
