package ermiao.travelserver.filter;

import ermiao.travelserver.common.TraceConstants;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class TraceIdFilterTest {

    private final TraceIdFilter filter = new TraceIdFilter();

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void validTraceIdHeader_shouldBeReusedAndExposedInResponse() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(TraceConstants.TRACE_ID_HEADER, "trace_12345678");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> traceIdDuringChain = new AtomicReference<>();
        MockFilterChain chain = new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
                traceIdDuringChain.set(MDC.get(TraceConstants.TRACE_ID));
            }
        };

        filter.doFilter(request, response, chain);

        assertThat(traceIdDuringChain.get()).isEqualTo("trace_12345678");
        assertThat(response.getHeader(TraceConstants.TRACE_ID_HEADER)).isEqualTo("trace_12345678");
        assertThat(MDC.get(TraceConstants.TRACE_ID)).isNull();
    }

    @Test
    void unsafeTraceIdHeader_shouldBeReplacedWithGeneratedId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(TraceConstants.TRACE_ID_HEADER, "bad trace\ninjected");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        String traceId = response.getHeader(TraceConstants.TRACE_ID_HEADER);
        assertThat(traceId).matches("[0-9a-f]{32}");
        assertThat(MDC.get(TraceConstants.TRACE_ID)).isNull();
    }

    @Test
    void missingHeader_shouldGenerateTraceId() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(new MockHttpServletRequest(), response, new MockFilterChain());

        assertThat(response.getHeader(TraceConstants.TRACE_ID_HEADER)).matches("[0-9a-f]{32}");
    }
}
