package com.jon.serviceflow.common.observability;

import com.jon.serviceflow.common.api.TraceIdResolver;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestCorrelationFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-ID";
    private static final Pattern SAFE_REQUEST_ID = Pattern.compile("[A-Za-z0-9._-]{1,100}");

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String traceId = resolveOrCreate(request.getHeader(REQUEST_ID_HEADER));
        request.setAttribute(TraceIdResolver.TRACE_ID_ATTRIBUTE, traceId);
        response.setHeader(REQUEST_ID_HEADER, traceId);

        try (MDC.MDCCloseable ignored = MDC.putCloseable(TraceIdResolver.TRACE_ID_MDC_KEY, traceId)) {
            filterChain.doFilter(request, response);
        }
    }

    private static String resolveOrCreate(String requestedId) {
        if (requestedId != null && SAFE_REQUEST_ID.matcher(requestedId).matches()) {
            return requestedId;
        }
        return UUID.randomUUID().toString();
    }
}
