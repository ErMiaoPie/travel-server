package ermiao.travelserver.controller;

import ermiao.travelserver.exception.GlobalExceptionHandler;
import ermiao.travelserver.security.LoginUser;
import ermiao.travelserver.service.TravelService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ChatControllerSseTest {

    private TravelService travelService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        travelService = Mockito.mock(TravelService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new ChatController(travelService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
        LoginUser user = new LoginUser(7L, "alice", "USER");
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                user, null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void chat_sseAsync_shouldStreamEvents() throws Exception {
        SseEmitter emitter = new SseEmitter(0L);
        when(travelService.chat(7L, null, "你好")).thenReturn(emitter);

        MvcResult result = mockMvc.perform(post("/api/travel/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.TEXT_EVENT_STREAM)
                        .content("{\"message\":\"你好\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();

        emitter.send(SseEmitter.event().data("{\"type\":\"session\",\"conversationId\":1}"));
        emitter.send(SseEmitter.event().data("{\"type\":\"chunk\",\"content\":\"杭州\"}"));
        emitter.send(SseEmitter.event().data("{\"type\":\"done\",\"done\":true,\"conversationId\":1}"));
        emitter.complete();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM))
                .andExpect(content().string(containsString("\"type\":\"session\"")))
                .andExpect(content().string(containsString("\"type\":\"chunk\"")))
                .andExpect(content().string(containsString("\"type\":\"done\"")));

        verify(travelService).chat(eq(7L), isNull(), eq("你好"));
    }

    @Test
    void chat_withConversationId_shouldPassItToService() throws Exception {
        SseEmitter emitter = new SseEmitter(0L);
        when(travelService.chat(7L, 5L, "继续")).thenReturn(emitter);

        MvcResult result = mockMvc.perform(post("/api/travel/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.TEXT_EVENT_STREAM)
                        .content("{\"message\":\"继续\",\"conversationId\":5}"))
                .andExpect(request().asyncStarted())
                .andReturn();

        emitter.complete();
        mockMvc.perform(asyncDispatch(result)).andExpect(status().isOk());

        verify(travelService).chat(7L, 5L, "继续");
    }

    @Test
    void chat_blankMessage_returnsJson400ThroughExceptionHandler() throws Exception {
        mockMvc.perform(post("/api/travel/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.TEXT_EVENT_STREAM)
                        .content("{\"message\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message", containsString("message")));

        verify(travelService, never()).chat(any(), any(), any());
    }

    @Test
    void chat_nonPositiveConversationId_returns400() throws Exception {
        mockMvc.perform(post("/api/travel/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"你好\",\"conversationId\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message", containsString("conversationId")));
    }
}
