package com.example.eventledger.gateway.remote;

import com.example.eventledger.gateway.config.AccountServiceProperties;
import com.example.eventledger.gateway.model.EventRequest;
import com.example.eventledger.gateway.model.EventType;
import com.example.eventledger.gateway.observability.JsonLogger;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

class RestAccountClientTest {
    @Test
    void propagatesTraceIdToAccountService() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        RestAccountClient client = client(restTemplate, new AccountServiceProperties("http://account-service", 100, 1, 1, 3, 5000));

        server.expect(once(), requestTo("http://account-service/accounts/acct-123/transactions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Trace-Id", "trace-propagated"))
                .andRespond(withStatus(HttpStatus.OK).contentType(MediaType.APPLICATION_JSON).body("{}"));

        client.applyTransaction(request("evt-1"), "trace-propagated");

        server.verify();
    }

    @Test
    void opensCircuitBreakerAfterRepeatedFailures() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        RestAccountClient client = client(restTemplate, new AccountServiceProperties("http://account-service", 100, 1, 1, 2, 5000));

        server.expect(once(), requestTo("http://account-service/accounts/acct-123/transactions"))
                .andRespond(withServerError());
        server.expect(once(), requestTo("http://account-service/accounts/acct-123/transactions"))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.applyTransaction(request("evt-1"), "trace"))
                .isInstanceOf(AccountServiceUnavailableException.class);
        assertThatThrownBy(() -> client.applyTransaction(request("evt-2"), "trace"))
                .isInstanceOf(AccountServiceUnavailableException.class);

        assertThatThrownBy(() -> client.applyTransaction(request("evt-3"), "trace"))
                .isInstanceOf(CircuitBreakerOpenException.class)
                .hasMessageContaining("circuit breaker is open");

        server.verify();
    }

    private RestAccountClient client(RestTemplate restTemplate, AccountServiceProperties properties) {
        return new RestAccountClient(
                restTemplate,
                properties,
                new SimpleCircuitBreaker(properties),
                new JsonLogger(new ObjectMapper())
        );
    }

    private EventRequest request(String eventId) {
        return new EventRequest(
                eventId,
                "acct-123",
                EventType.CREDIT,
                new BigDecimal("100.00"),
                "USD",
                Instant.parse("2026-05-15T14:00:00Z"),
                Map.of()
        );
    }
}
