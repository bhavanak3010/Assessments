package com.schwab.eventledger.gateway.dto;

import com.schwab.eventledger.gateway.model.EventType;

import java.math.BigDecimal;
import java.time.Instant;

public record AccountTransactionRequest(
        String eventId,
        EventType type,
        BigDecimal amount,
        String currency,
        Instant eventTimestamp
) {
}
