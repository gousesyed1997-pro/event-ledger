package com.example.eventledger.gateway.web;

import com.example.eventledger.gateway.events.EventRepository;
import com.example.eventledger.gateway.model.AccountBalanceResponse;
import com.example.eventledger.gateway.model.EventRequest;
import com.example.eventledger.gateway.remote.AccountClient;
import com.example.eventledger.gateway.remote.AccountServiceUnavailableException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class EventControllerTest {
    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @MockBean
    AccountClient accountClient;

    @Autowired
    EventRepository eventRepository;

    @BeforeEach
    void setUp() {
        eventRepository.deleteAll();
    }

    @Test
    void acceptsEventAndTreatsDuplicateAsIdempotent() throws Exception {
        String json = objectMapper.writeValueAsString(event("evt-controller-1", "CREDIT", "100.00", "2026-05-15T14:00:00Z"));

        mockMvc.perform(post("/events")
                        .header("X-Trace-Id", "trace-gateway")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Trace-Id", "trace-gateway"))
                .andExpect(jsonPath("$.eventId", is("evt-controller-1")));

        mockMvc.perform(post("/events")
                        .header("X-Trace-Id", "trace-gateway-duplicate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId", is("evt-controller-1")));

        verify(accountClient).applyTransaction(any(EventRequest.class), eq("trace-gateway"));
        verifyNoMoreInteractions(accountClient);
    }

    @Test
    void returnsEventsForAccountInChronologicalOrder() throws Exception {
        mockMvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(event("evt-late", "DEBIT", "10.00", "2026-05-15T15:00:00Z"))))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(event("evt-early", "CREDIT", "20.00", "2026-05-15T14:00:00Z"))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/events?account=acct-123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventId", is("evt-early")))
                .andExpect(jsonPath("$[1].eventId", is("evt-late")));
    }

    @Test
    void rejectsInvalidEventPayload() throws Exception {
        Map<String, Object> invalid = event("evt-invalid", "TRANSFER", "-1.00", "2026-05-15T14:00:00Z");

        mockMvc.perform(post("/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.messages[0]", containsString("type must be CREDIT or DEBIT")));
    }

    @Test
    void returnsServiceUnavailableWhenAccountServiceCannotApplyTransactionButReadsStillWork() throws Exception {
        doThrow(new AccountServiceUnavailableException("Account Service is unavailable"))
                .when(accountClient).applyTransaction(any(EventRequest.class), any(String.class));

        mockMvc.perform(post("/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(event("evt-down", "CREDIT", "100.00", "2026-05-15T14:00:00Z"))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error", is("Account Service unavailable")));

        mockMvc.perform(get("/events/evt-down"))
                .andExpect(status().isNotFound());
    }

    @Test
    void balanceProxyReturnsClearUnavailableError() throws Exception {
        when(accountClient.getBalance(eq("acct-123"), any(String.class)))
                .thenThrow(new AccountServiceUnavailableException("Account Service is unavailable"));

        mockMvc.perform(get("/accounts/acct-123/balance"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.messages[0]", is("Account Service is unavailable")));
    }

    private Map<String, Object> event(String eventId, String type, String amount, String timestamp) {
        return Map.of(
                "eventId", eventId,
                "accountId", "acct-123",
                "type", type,
                "amount", new BigDecimal(amount),
                "currency", "USD",
                "eventTimestamp", Instant.parse(timestamp).toString(),
                "metadata", Map.of("source", "test")
        );
    }
}
