package com.schwab.eventledger.gateway.service.impl;

import com.schwab.eventledger.gateway.dto.AccountBalanceResponse;
import com.schwab.eventledger.gateway.dto.AccountTransactionRequest;
import com.schwab.eventledger.gateway.dto.AccountTransactionResponse;
import com.schwab.eventledger.gateway.exception.AccountServiceUnavailableException;
import com.schwab.eventledger.gateway.service.AccountClient;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class RestAccountClient implements AccountClient {

    private static final Logger log = LoggerFactory.getLogger(RestAccountClient.class);
    private static final String RESILIENCE_NAME = "accountService";

    private final RestClient restClient;

    public RestAccountClient(RestClient accountServiceRestClient) {
        this.restClient = accountServiceRestClient;
    }

    @Override
    @Retry(name = RESILIENCE_NAME)
    @CircuitBreaker(name = RESILIENCE_NAME, fallbackMethod = "applyTransactionFallback")
    public AccountTransactionResponse applyTransaction(String accountId, AccountTransactionRequest request) {
        try {
            return restClient.post()
                    .uri("/accounts/{accountId}/transactions", accountId)
                    .body(request)
                    .retrieve()
                    .body(AccountTransactionResponse.class);
        } catch (RestClientException ex) {
            throw new AccountServiceUnavailableException("Account Service is unavailable while applying transaction", ex);
        }
    }

    @Override
    @Retry(name = RESILIENCE_NAME)
    @CircuitBreaker(name = RESILIENCE_NAME, fallbackMethod = "getBalanceFallback")
    public AccountBalanceResponse getBalance(String accountId) {
        try {
            return restClient.get()
                    .uri("/accounts/{accountId}/balance", accountId)
                    .retrieve()
                    .body(AccountBalanceResponse.class);
        } catch (RestClientException ex) {
            throw new AccountServiceUnavailableException("Account Service is unavailable while reading balance", ex);
        }
    }

    public AccountTransactionResponse applyTransactionFallback(String accountId, AccountTransactionRequest request, Throwable failure) {
        log.warn("Account Service call failed for eventId={} accountId={}", request.eventId(), accountId, failure);
        throw new AccountServiceUnavailableException("Account Service is temporarily unavailable. Please retry later.", failure);
    }

    public AccountBalanceResponse getBalanceFallback(String accountId, Throwable failure) {
        log.warn("Account Service balance call failed for accountId={}", accountId, failure);
        throw new AccountServiceUnavailableException("Account Service is temporarily unavailable. Please retry later.", failure);
    }
}
