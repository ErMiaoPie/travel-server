package ermiao.travelserver.controller;

import ermiao.travelserver.common.UserRole;
import ermiao.travelserver.common.UserStatus;
import ermiao.travelserver.entity.SysUser;
import ermiao.travelserver.mapper.ChatMessageMapper;
import ermiao.travelserver.mapper.ChatSessionMapper;
import ermiao.travelserver.mapper.CityMapper;
import ermiao.travelserver.mapper.LlmCallLogMapper;
import ermiao.travelserver.mapper.SysUserMapper;
import ermiao.travelserver.mapper.TravelPlanMapper;
import ermiao.travelserver.mapper.UserFootprintMapper;
import ermiao.travelserver.request.LoginRequest;
import ermiao.travelserver.response.LoginResponse;
import ermiao.travelserver.response.PageResponse;
import ermiao.travelserver.response.UserInfoResponse;
import ermiao.travelserver.security.JwtService;
import ermiao.travelserver.security.LoginUser;
import ermiao.travelserver.security.RestAccessDeniedHandler;
import ermiao.travelserver.security.RestAuthenticationEntryPoint;
import ermiao.travelserver.security.SecurityConfig;
import ermiao.travelserver.service.AdminCityService;
import ermiao.travelserver.service.AuthService;
import ermiao.travelserver.service.CityService;
import ermiao.travelserver.service.RateLimitService;
import ermiao.travelserver.service.UserService;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Controller 层安全测试：真实加载 SecurityConfig + JwtAuthenticationFilter，
 * 使用 MockMvc 校验 401 / 403 / 公开接口放行 / 限流 429 与统一 JSON 错误结构。
 */
@WebMvcTest(controllers = {
        AuthController.class,
        CityController.class,
        UserController.class,
        AdminCityController.class
})
@Import({SecurityConfig.class, RestAuthenticationEntryPoint.class, RestAccessDeniedHandler.class})
class SecurityMockMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private SysUserMapper sysUserMapper;
    @MockitoBean
    private ChatMessageMapper chatMessageMapper;
    @MockitoBean
    private ChatSessionMapper chatSessionMapper;
    @MockitoBean
    private CityMapper cityMapper;
    @MockitoBean
    private LlmCallLogMapper llmCallLogMapper;
    @MockitoBean
    private TravelPlanMapper travelPlanMapper;
    @MockitoBean
    private UserFootprintMapper userFootprintMapper;
    @MockitoBean
    private AuthService authService;
    @MockitoBean
    private CityService cityService;
    @MockitoBean
    private UserService userService;
    @MockitoBean
    private AdminCityService adminCityService;
    @MockitoBean
    private RateLimitService rateLimitService;

    @BeforeEach
    void setUp() {
        lenient().when(rateLimitService.tryAcquire(anyString())).thenReturn(true);
    }

    @Test
    void protectedEndpoint_withoutToken_returns401Json() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.message").value("未登录或登录已过期"));
    }

    @Test
    void protectedEndpoint_withInvalidToken_returns401Json() throws Exception {
        when(jwtService.parseToken("bad-token")).thenThrow(new JwtException("invalid"));

        mockMvc.perform(get("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer bad-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    void protectedEndpoint_withValidToken_returnsCurrentUser() throws Exception {
        authenticate("valid-token", 1L, "alice", UserRole.USER, UserStatus.ACTIVE);
        UserInfoResponse info = new UserInfoResponse();
        info.setId(1L);
        info.setUsername("alice");
        info.setNickname("小爱");
        info.setRole("USER");
        info.setStatus("ACTIVE");
        when(userService.getCurrentUser(1L)).thenReturn(info);

        mockMvc.perform(get("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer valid-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.username").value("alice"));
    }

    @Test
    void protectedEndpoint_tokenOfDisabledUser_returns401() throws Exception {
        authenticate("disabled-token", 1L, "alice", UserRole.USER, UserStatus.DISABLED);

        mockMvc.perform(get("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer disabled-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
        verifyNoInteractions(userService);
    }

    @Test
    void adminEndpoint_withNormalUser_returns403Json() throws Exception {
        authenticate("user-token", 1L, "alice", UserRole.USER, UserStatus.ACTIVE);

        mockMvc.perform(get("/api/admin/cities")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer user-token"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.message").value("无权访问"));
        verifyNoInteractions(adminCityService);
    }

    @Test
    void adminEndpoint_withAdmin_returns200() throws Exception {
        authenticate("admin-token", 1L, "admin", UserRole.ADMIN, UserStatus.ACTIVE);
        when(adminCityService.pageCities(1L, 1, 10, null, null))
                .thenReturn(PageResponse.of(1, 10, 0, List.of()));

        mockMvc.perform(get("/api/admin/cities")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer admin-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.records").isArray());
    }

    @Test
    void loginEndpoint_isPublicAndAccessibleWithoutToken() throws Exception {
        LoginResponse response = new LoginResponse();
        response.setAccessToken("jwt-token");
        response.setTokenType("Bearer");
        response.setExpiresIn(86400L);
        when(authService.login(any(LoginRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":\"secret1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.accessToken").value("jwt-token"));
    }

    @Test
    void rateLimitExceeded_returns429Json() throws Exception {
        authenticate("user-token", 1L, "alice", UserRole.USER, UserStatus.ACTIVE);
        when(rateLimitService.tryAcquire(anyString())).thenReturn(false);

        mockMvc.perform(get("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer user-token"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value(429))
                .andExpect(jsonPath("$.message").value("请求过于频繁，请稍后重试"));
        verifyNoInteractions(userService);
    }

    @Test
    void citiesEndpoint_withValidToken_returnsCachedList() throws Exception {
        authenticate("user-token", 1L, "alice", UserRole.USER, UserStatus.ACTIVE);
        when(cityService.listCities()).thenReturn(List.of());

        mockMvc.perform(get("/api/cities")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer user-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray());
    }

    private void authenticate(String token, Long id, String username, UserRole role, UserStatus status) {
        when(jwtService.parseToken(token)).thenReturn(new LoginUser(id, username, role.name()));
        SysUser user = new SysUser();
        user.setId(id);
        user.setUsername(username);
        user.setRole(role.name());
        user.setStatus(status.name());
        when(sysUserMapper.selectById(eq(id))).thenReturn(user);
    }
}
