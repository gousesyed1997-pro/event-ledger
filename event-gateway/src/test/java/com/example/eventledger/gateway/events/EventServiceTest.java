package com.example.eventledger.gateway.events;

import com.example.eventledger.gateway.model.AccountBalanceResponse;
import com.example.eventledger.gateway.model.EventRequest;
import com.example.eventledger.gateway.model.EventType;
import com.example.eventledger.gateway.remote.AccountClient;
import com.example.eventledger.gateway.remote.AccountServiceUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@SpringBootTest
class EventServiceTest {
    @Autowired
    EventService eventService;

    @Autowired
    EventRepository eventRepository;

    @MockBean
    AccountClient accountClient;

    @BeforeEach
    void setUp() {
        eventRepository.deleteAll();
        reset(accountClient);
        when(accountClient.getBalance(anyString(), anyString()))
                .thenReturn(new AccountBalanceResponse("acct-123", BigDecimal.ZERO, "USD"));
    }

    @Test
    void duplicateSubmissionReturnsOriginalEventAndDoesNotCallAccountServiceAgain() {
        EventRequest request = request("evt-1", EventType.CREDIT, "100.00", "2026-05-15T14:00:00Z");

        EventSubmission first = eventService.submit(request, "trace-1");
        EventSubmission duplicate = eventService.submit(request, "trace-2");

        assertThat(first.status()).isEqualTo(HttpStatus.CREATED);
        assertThat(duplicate.status()).isEqualTo(HttpStatus.OK);
        assertThat(duplicate.event()).isEqualTo(first.event());
        verify(accountClient).applyTransaction(any(EventRequest.class), anyString());
        verifyNoMoreInteractions(accountClient);
    }

    @Test
    void listsAccountEventsByEventTimestamp() {
        eventService.submit(request("evt-2", EventType.DEBIT, "25.00", "2026-05-15T15:00:00Z"), "trace");
        eventService.submit(request("evt-1", EventType.CREDIT, "100.00", "2026-05-15T14:00:00Z"), "trace");

        assertThat(eventService.findByAccount("acct-123"))
                .extracting(EventRecord -> EventRecord.eventId())
                .containsExactly("evt-1", "evt-2");
    }

    @Test
    void unavailableAccountServiceDoesNotStoreEvent() {
        doThrow(new AccountServiceUnavailableException("Account Service is unavailable"))
                .when(accountClient).applyTransaction(any(EventRequest.class), anyString());

        assertThatThrownBy(() -> eventService.submit(request("evt-fail", EventType.CREDIT, "10.00", "2026-05-15T14:00:00Z"), "trace"))
                .isInstanceOf(AccountServiceUnavailableException.class);

        assertThat(eventService.find("evt-fail")).isEmpty();
    }

    private EventRequest request(String eventId, EventType type, String amount, String timestamp) {
        return new EventRequest(
                eventId,
                "acct-123",
                type,
                new BigDecimal(amount),
                "USD",
                Instant.parse(timestamp),
                Map.of("source", "test")
        );
    }
}