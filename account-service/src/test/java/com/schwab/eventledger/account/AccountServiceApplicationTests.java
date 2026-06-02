package com.schwab.eventledger.account;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AccountServiceApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void appliesTransactionsIdempotentlyAndComputesBalance() throws Exception {
        mockMvc.perform(post("/accounts/acct-account-1/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "eventId": "evt-account-credit",
                                  "type": "CREDIT",
                                  "amount": 150.00,
                                  "currency": "USD",
                                  "eventTimestamp": "2026-05-15T14:02:11Z"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.duplicate", is(false)));

        mockMvc.perform(post("/accounts/acct-account-1/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "eventId": "evt-account-credit",
                                  "type": "CREDIT",
                                  "amount": 150.00,
                                  "currency": "USD",
                                  "eventTimestamp": "2026-05-15T14:02:11Z"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicate", is(true)));

        mockMvc.perform(post("/accounts/acct-account-1/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "eventId": "evt-account-debit",
                                  "type": "DEBIT",
                                  "amount": 40.00,
                                  "currency": "USD",
                                  "eventTimestamp": "2026-05-15T13:02:11Z"
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/accounts/acct-account-1/balance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance", is(110.0000)));
    }

    @Test
    void rejectsInvalidTransactionPayload() throws Exception {
        mockMvc.perform(post("/accounts/acct-invalid/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "eventId": "evt-invalid",
                                  "type": "WIRE",
                                  "amount": -1,
                                  "currency": "US",
                                  "eventTimestamp": "2026-05-15T14:02:11Z"
                }
                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("Malformed request body or unsupported enum value")));
    }

    @Test
    void echoesIncomingTraceId() throws Exception {
        mockMvc.perform(get("/health").header("X-Trace-Id", "trace-account-test"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Trace-Id", "trace-account-test"));
    }
}
