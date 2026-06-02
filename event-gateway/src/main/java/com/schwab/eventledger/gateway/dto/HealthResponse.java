package com.schwab.eventledger.gateway.dto;

import java.time.Instant;
import java.util.Map;

public record HealthResponse(
        String status,
        String service,
        Instant timestamp,
        Map<String, String> diagnostics
) {
}
