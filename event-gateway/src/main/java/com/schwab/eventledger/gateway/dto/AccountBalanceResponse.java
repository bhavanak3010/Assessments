package com.schwab.eventledger.gateway.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record AccountBalanceResponse(
        String accountId,
        BigDecimal balance,
        String currency,
        Instant updatedAt
) {
}
