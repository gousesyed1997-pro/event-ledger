package com.example.eventledger.gateway.remote;

import com.example.eventledger.gateway.config.AccountServiceProperties;
import com.example.eventledger.gateway.model.AccountBalanceResponse;
import com.example.eventledger.gateway.model.EventRequest;
import com.example.eventledger.gateway.observability.JsonLogger;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Component
public class RestAccountClient implements AccountClient {
    static final String TRACE_HEADER = "X-Trace-Id";

    private final RestTemplate restTemplate;
    private final AccountServiceProperties properties;
    private final SimpleCircuitBreaker circuitBreaker;
    private final JsonLogger logger;

    public RestAccountClient(
            RestTemplate restTemplate,
            AccountServiceProperties properties,
            SimpleCircuitBreaker circuitBreaker,
            JsonLogger logger) {
        this.restTemplate = restTemplate;
        this.properties = properties;
        this.circuitBreaker = circuitBreaker;
        this.logger = logger;
    }

    @Override
    public void applyTransaction(EventRequest request, String traceId) {
        callWithRetry(() -> {
            HttpHeaders headers = headers(traceId);
            String url = properties.url() + "/accounts/" + request.accountId() + "/transactions";
            restTemplate.postForEntity(url, new HttpEntity<>(request, headers), Void.class);
            return null;
        }, traceId, "apply transaction");
    }

    @Override
    public AccountBalanceResponse getBalance(String accountId, String traceId) {
        return callWithRetry(() -> {
            String url = properties.url() + "/accounts/" + accountId + "/balance";
            ResponseEntity<AccountBalanceResponse> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    new HttpEntity<>(headers(traceId)),
                    AccountBalanceResponse.class);
            return response.getBody();
        }, traceId, "get balance");
    }

    private <T> T callWithRetry(RemoteCall<T> call, String traceId, String operation) {
        circuitBreaker.beforeCall();
        RestClientException lastFailure = null;
        for (int attempt = 1; attempt <= properties.maxAttempts(); attempt++) {
            try {
                T result = call.execute();
                circuitBreaker.onSuccess();
                return result;
            } catch (RestClientException ex) {
                lastFailure = ex;
                logger.error(traceId, "account service call failed", Map.of(
                        "operation", operation,
                        "attempt", attempt,
                        "reason", ex.getClass().getSimpleName()
                ));
                sleepBeforeRetry(attempt);
            }
        }
        circuitBreaker.onFailure();
        throw new AccountServiceUnavailableException("Account Service is unavailable", lastFailure);
    }

    private void sleepBeforeRetry(int attempt) {
        if (attempt >= properties.maxAttempts()) {
            return;
        }
        try {
            Thread.sleep(properties.backoffMs() * attempt);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AccountServiceUnavailableException("Interrupted while waiting to retry Account Service", e);
        }
    }

    private HttpHeaders headers(String traceId) {
        HttpHeaders headers = new HttpHeaders();
        headers.set(TRACE_HEADER, traceId);
        return headers;
    }

    private interface RemoteCall<T> {
        T execute();
    }
}
