package ermiao.travelserver.controller;

import ermiao.travelserver.exception.GlobalExceptionHandler;
import ermiao.travelserver.response.AdminCityResponse;
import ermiao.travelserver.security.LoginUser;
import ermiao.travelserver.service.AdminCityService;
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

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminCityControllerTest {

    private AdminCityService adminCityService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        adminCityService = Mockito.mock(AdminCityService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminCityController(adminCityService))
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
    void create_validRequest_delegatesWithOperatorId() throws Exception {
        AdminCityResponse response = new AdminCityResponse();
        response.setId(11L);
        response.setName("苏州");
        response.setStatus("ACTIVE");
        when(adminCityService.createCity(eq(1L), any())).thenReturn(response);

        mockMvc.perform(post("/api/admin/cities")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"苏州\",\"province\":\"江苏省\",\"hot\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(11))
                .andExpect(jsonPath("$.data.name").value("苏州"));

        verify(adminCityService).createCity(eq(1L), any());
    }

    @Test
    void create_blankName_returns400() throws Exception {
        mockMvc.perform(post("/api/admin/cities")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message", containsString("name")));
    }

    @Test
    void update_invalidStatus_returns400() throws Exception {
        mockMvc.perform(put("/api/admin/cities/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"杭州\",\"status\":\"DELETED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message", containsString("status")));
    }
}
