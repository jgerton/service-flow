package com.jon.serviceflow.common.observability;

import static org.assertj.core.api.Assertions.assertThat;

import com.jon.serviceflow.common.api.TraceIdResolver;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestCorrelationFilterTest {

    private final RequestCorrelationFilter filter = new RequestCorrelationFilter();

    @Test
    void propagatesSafeRequestIdThroughRequestResponseAndLoggingContext() throws Exception {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        request.addHeader(RequestCorrelationFilter.REQUEST_ID_HEADER, "request-123");
        var observedMdc = new AtomicReference<String>();

        filter.doFilter(request, response, (ignoredRequest, ignoredResponse) ->
                observedMdc.set(MDC.get(TraceIdResolver.TRACE_ID_MDC_KEY)));

        assertThat(request.getAttribute(TraceIdResolver.TRACE_ID_ATTRIBUTE)).isEqualTo("request-123");
        assertThat(response.getHeader(RequestCorrelationFilter.REQUEST_ID_HEADER)).isEqualTo("request-123");
        assertThat(observedMdc).hasValue("request-123");
        assertThat(MDC.get(TraceIdResolver.TRACE_ID_MDC_KEY)).isNull();
    }

    @Test
    void replacesUnsafeRequestId() throws Exception {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        request.addHeader(RequestCorrelationFilter.REQUEST_ID_HEADER, "unsafe value\nforged-header");

        filter.doFilter(request, response, (ignoredRequest, ignoredResponse) -> {});

        assertThat(response.getHeader(RequestCorrelationFilter.REQUEST_ID_HEADER))
                .matches("[0-9a-f-]{36}")
                .doesNotContain("forged");
    }
}
