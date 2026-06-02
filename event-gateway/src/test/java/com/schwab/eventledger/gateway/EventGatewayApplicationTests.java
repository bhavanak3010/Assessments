package com.schwab.eventledger.gateway;

import com.schwab.eventledger.gateway.dto.AccountBalanceResponse;
import com.schwab.eventledger.gateway.dto.AccountTransactionRequest;
import com.schwab.eventledger.gateway.dto.AccountTransactionResponse;
import com.schwab.eventledger.gateway.exception.AccountServiceUnavailableException;
import com.schwab.eventledger.gateway.model.EventType;
import com.schwab.eventledger.gateway.service.AccountClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;

import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class EventGatewayApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AccountClient accountClient;

    @Test
    void submitsDuplicateEventOnlyOnceAndListsChronologically() throws Exception {
        reset(accountClient);
        when(accountClient.applyTransaction(eq("acct-gateway-1"), any(AccountTransactionRequest.class)))
                .thenReturn(new AccountTransactionResponse(
                        "evt-gateway-late",
                        "acct-gateway-1",
                        EventType.CREDIT,
                        new BigDecimal("150.00"),
                        "USD",
                        Instant.parse("2026-05-15T14:02:11Z"),
                        Instant.now(),
                        false
                ))
                .thenReturn(new AccountTransactionResponse(
                        "evt-gateway-early",
                        "acct-gateway-1",
                        EventType.DEBIT,
                        new BigDecimal("20.00"),
                        "USD",
                        Instant.parse("2026-05-15T13:02:11Z"),
                        Instant.now(),
                        false
                ));

        mockMvc.perform(post("/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "eventId": "evt-gateway-late",
                                  "accountId": "acct-gateway-1",
                                  "type": "CREDIT",
                                  "amount": 150.00,
                                  "currency": "USD",
                                  "eventTimestamp": "2026-05-15T14:02:11Z",
                                  "metadata": {"source": "mainframe-batch"}
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.duplicate", is(false)));

        mockMvc.perform(post("/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "eventId": "evt-gateway-late",
                                  "accountId": "acct-gateway-1",
                                  "type": "CREDIT",
                                  "amount": 150.00,
                                  "currency": "USD",
                                  "eventTimestamp": "2026-05-15T14:02:11Z",
                                  "metadata": {"source": "mainframe-batch"}
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicate", is(true)));

        mockMvc.perform(post("/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "eventId": "evt-gateway-early",
                                  "accountId": "acct-gateway-1",
                                  "type": "DEBIT",
                                  "amount": 20.00,
                                  "currency": "USD",
                                  "eventTimestamp": "2026-05-15T13:02:11Z"
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/events").param("account", "acct-gateway-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventId", is("evt-gateway-early")))
                .andExpect(jsonPath("$[1].eventId", is("evt-gateway-late")));

        verify(accountClient, times(2)).applyTransaction(eq("acct-gateway-1"), any(AccountTransactionRequest.class));
    }

    @Test
    void returnsServiceUnavailableWithoutPersistingWhenAccountServiceFails() throws Exception {
        reset(accountClient);
        when(accountClient.applyTransaction(eq("acct-down"), any(AccountTransactionRequest.class)))
                .thenThrow(new AccountServiceUnavailableException("Account Service is temporarily unavailable. Please retry later."));

        mockMvc.perform(post("/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "eventId": "evt-account-down",
                                  "accountId": "acct-down",
                                  "type": "CREDIT",
                                  "amount": 75.00,
                                  "currency": "USD",
                                  "eventTimestamp": "2026-05-15T15:02:11Z"
                                }
                                """))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message", is("Account Service is temporarily unavailable. Please retry later.")));

        mockMvc.perform(get("/events/evt-account-down"))
                .andExpect(status().isNotFound());
    }

    @Test
    void readEndpointsWorkWhileAccountServiceIsUnavailable() throws Exception {
        reset(accountClient);
        when(accountClient.applyTransaction(eq("acct-readable"), any(AccountTransactionRequest.class)))
                .thenReturn(new AccountTransactionResponse(
                        "evt-readable",
                        "acct-readable",
                        EventType.CREDIT,
                        new BigDecimal("25.00"),
                        "USD",
                        Instant.parse("2026-05-15T16:02:11Z"),
                        Instant.now(),
                        false
                ));

        mockMvc.perform(post("/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "eventId": "evt-readable",
                                  "accountId": "acct-readable",
                                  "type": "CREDIT",
                                  "amount": 25.00,
                                  "currency": "USD",
                                  "eventTimestamp": "2026-05-15T16:02:11Z"
                                }
                                """))
                .andExpect(status().isCreated());

        when(accountClient.getBalance("acct-readable"))
                .thenThrow(new AccountServiceUnavailableException("Account Service is temporarily unavailable. Please retry later."));

        mockMvc.perform(get("/events/evt-readable"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId", is("evt-readable")));

        mockMvc.perform(get("/accounts/acct-readable/balance"))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void validatesInputAndEchoesTraceId() throws Exception {
        mockMvc.perform(post("/events")
                        .header("X-Trace-Id", "trace-gateway-test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "eventId": "",
                                  "accountId": "acct-invalid",
                                  "type": "CREDIT",
                                  "amount": 0,
                                  "currency": "USD",
                                  "eventTimestamp": "2026-05-15T16:02:11Z"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("X-Trace-Id", "trace-gateway-test"))
                .andExpect(jsonPath("$.message", is("Validation failed")));
    }
}
