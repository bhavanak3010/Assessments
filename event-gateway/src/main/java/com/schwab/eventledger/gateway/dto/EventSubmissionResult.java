package com.schwab.eventledger.gateway.dto;

public record EventSubmissionResult(
        EventResponse response,
        boolean duplicate
) {
}
