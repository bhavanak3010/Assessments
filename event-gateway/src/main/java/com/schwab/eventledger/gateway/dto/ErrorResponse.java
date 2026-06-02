package com.schwab.eventledger.gateway.dto;

import java.time.Instant;
import java.util.Map;

public record ErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String traceId,
        Map<String, String> fieldErrors
) {
}
