package com.schwab.eventledger.account.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record AccountResponse(
        String accountId,
        BigDecimal balance,
        String currency,
        Instant updatedAt,
        List<TransactionResponse> recentTransactions
) {
}
