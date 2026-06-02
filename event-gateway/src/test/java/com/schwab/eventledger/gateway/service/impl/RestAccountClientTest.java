package com.schwab.eventledger.gateway.service.impl;

import com.schwab.eventledger.gateway.dto.AccountTransactionRequest;
import com.schwab.eventledger.gateway.model.EventType;
import com.schwab.eventledger.gateway.util.TraceContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.test.web.client.MockRestServiceServer;

import java.math.BigDecimal;
import java.time.Instant;

import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

class RestAccountClientTest {

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void propagatesTraceIdToAccountService() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RestClient restClient = builder
                .baseUrl("http://account-service.test")
                .requestInterceptor((request, body, execution) -> {
                    request.getHeaders().set(TraceContext.TRACE_ID_HEADER, MDC.get(TraceContext.TRACE_ID_MDC_KEY));
                    return execution.execute(request, body);
                })
                .build();

        server.expect(once(), requestTo("http://account-service.test/accounts/acct-trace/transactions"))
                .andExpect(header("X-Trace-Id", "trace-client-test"))
                .andRespond(withStatus(HttpStatus.CREATED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {
                                  "eventId": "evt-trace",
                                  "accountId": "acct-trace",
                                  "type": "CREDIT",
                                  "amount": 10.00,
                                  "currency": "USD",
                                  "eventTimestamp": "2026-05-15T16:02:11Z",
                                  "appliedAt": "2026-05-15T16:02:12Z",
                                  "duplicate": false
                                }
                                """));

        MDC.put(TraceContext.TRACE_ID_MDC_KEY, "trace-client-test");
        RestAccountClient client = new RestAccountClient(restClient);
        client.applyTransaction("acct-trace", new AccountTransactionRequest(
                "evt-trace",
                EventType.CREDIT,
                new BigDecimal("10.00"),
                "USD",
                Instant.parse("2026-05-15T16:02:11Z")
        ));

        server.verify();
    }
}
