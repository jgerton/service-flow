package com.jon.serviceflow.common.api;

import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

@Component
public class TraceIdResolver {

    public static final String TRACE_ID_ATTRIBUTE = "traceId";
    public static final String TRACE_ID_MDC_KEY = "traceId";

    public String resolve(HttpServletRequest request) {
        Object attribute = request.getAttribute(TRACE_ID_ATTRIBUTE);
        if (attribute instanceof String traceId && !traceId.isBlank()) {
            return traceId;
        }
        String mdcTraceId = MDC.get(TRACE_ID_MDC_KEY);
        return mdcTraceId == null || mdcTraceId.isBlank() ? UUID.randomUUID().toString() : mdcTraceId;
    }
}
