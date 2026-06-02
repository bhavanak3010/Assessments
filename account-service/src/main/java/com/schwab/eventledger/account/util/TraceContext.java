package com.schwab.eventledger.account.util;

import org.springframework.util.StringUtils;

import java.util.UUID;

public final class TraceContext {

    public static final String TRACE_ID_HEADER = "X-Trace-Id";
    public static final String TRACE_ID_MDC_KEY = "traceId";

    private TraceContext() {
    }

    public static String resolveTraceId(String incomingTraceId) {
        if (StringUtils.hasText(incomingTraceId)) {
            return incomingTraceId;
        }
        return UUID.randomUUID().toString().replace("-", "");
    }
}
