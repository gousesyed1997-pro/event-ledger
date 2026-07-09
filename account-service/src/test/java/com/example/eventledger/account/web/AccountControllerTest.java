package com.example.eventledger.account.web;

import com.example.eventledger.account.ledger.TransactionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AccountControllerTest {
    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    TransactionRepository transactionRepository;

    @BeforeEach
    void setUp() {
        transactionRepository.deleteAll();
    }

    @Test
    void appliesTransactionAndReturnsBalanceWithTraceHeader() throws Exception {
        Map<String, Object> payload = Map.of(
                "eventId", "evt-controller-1",
                "accountId", "acct-controller",
                "type", "CREDIT",
                "amount", new BigDecimal("42.50"),
                "currency", "USD",
                "eventTimestamp", Instant.parse("2026-05-15T14:02:11Z").toString()
        );

        mockMvc.perform(post("/accounts/acct-controller/transactions")
                        .header("X-Trace-Id", "trace-account-test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Trace-Id", "trace-account-test"))
                .andExpect(jsonPath("$.eventId", is("evt-controller-1")));

        mockMvc.perform(get("/accounts/acct-controller/balance")
                        .header("X-Trace-Id", "trace-account-test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance", is(42.50)));
    }
}
