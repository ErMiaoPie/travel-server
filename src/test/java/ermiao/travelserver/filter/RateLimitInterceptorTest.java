package ermiao.travelserver.filter;

import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.security.LoginUser;
import ermiao.travelserver.service.RateLimitService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.method.HandlerMethod;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RateLimitInterceptorTest {

    @Mock
    private RateLimitService rateLimitService;

    private RateLimitInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new RateLimitInterceptor(rateLimitService);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void preHandle_authenticatedUser_shouldUseUserIdKey() throws Exception {
        LoginUser loginUser = new LoginUser(7L, "alice", "USER");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));
        when(rateLimitService.tryAcquire("travel:rate:user:7")).thenReturn(true);

        boolean result = interceptor.preHandle(new MockHttpServletRequest(), new MockHttpServletResponse(), handler());

        assertThat(result).isTrue();
        verify(rateLimitService).tryAcquire("travel:rate:user:7");
    }

    @Test
    void preHandle_anonymous_shouldPreferRealIpHeader() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Real-IP", " 10.0.0.8 ");
        when(rateLimitService.tryAcquire("travel:rate:ip:10.0.0.8")).thenReturn(true);

        interceptor.preHandle(request, new MockHttpServletResponse(), handler());

        verify(rateLimitService).tryAcquire("travel:rate:ip:10.0.0.8");
    }

    @Test
    void preHandle_anonymous_shouldUseFirstForwardedForIp() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-For", " 10.0.0.9 , 10.0.0.1");
        when(rateLimitService.tryAcquire("travel:rate:ip:10.0.0.9")).thenReturn(true);

        interceptor.preHandle(request, new MockHttpServletResponse(), handler());

        verify(rateLimitService).tryAcquire("travel:rate:ip:10.0.0.9");
    }

    @Test
    void preHandle_anonymous_shouldFallbackToRemoteAddr() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");
        when(rateLimitService.tryAcquire("travel:rate:ip:127.0.0.1")).thenReturn(true);

        interceptor.preHandle(request, new MockHttpServletResponse(), handler());

        verify(rateLimitService).tryAcquire("travel:rate:ip:127.0.0.1");
    }

    @Test
    void preHandle_rejected_shouldThrowTooManyRequests() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");
        when(rateLimitService.tryAcquire("travel:rate:ip:127.0.0.1")).thenReturn(false);

        assertThatThrownBy(() -> interceptor.preHandle(request, new MockHttpServletResponse(), handler()))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.TOO_MANY_REQUESTS);
    }

    @Test
    void preHandle_optionsRequest_shouldBypassRateLimit() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/api/cities");

        assertThat(interceptor.preHandle(request, new MockHttpServletResponse(), handler())).isTrue();
        verifyNoInteractions(rateLimitService);
    }

    @Test
    void preHandle_nonHandlerMethod_shouldBypassRateLimit() {
        assertThat(interceptor.preHandle(new MockHttpServletRequest(), new MockHttpServletResponse(),
                new Object())).isTrue();
        verifyNoInteractions(rateLimitService);
    }

    private static HandlerMethod handler() throws Exception {
        Method method = RateLimitInterceptorTest.class.getDeclaredMethod("dummyEndpoint");
        return new HandlerMethod(new RateLimitInterceptorTest(), method);
    }

    @SuppressWarnings("unused")
    private void dummyEndpoint() {
    }
}
