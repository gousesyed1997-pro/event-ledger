package com.example.eventledger.gateway.remote;

import com.example.eventledger.gateway.config.AccountServiceProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

@Component
public class SimpleCircuitBreaker {
    private final int failureThreshold;
    private final long openMs;
    private final Clock clock;
    private int failures;
    private Instant openedAt;

    @Autowired
    public SimpleCircuitBreaker(AccountServiceProperties properties) {
        this(properties.circuitBreakerFailureThreshold(), properties.circuitBreakerOpenMs(), Clock.systemUTC());
    }

    SimpleCircuitBreaker(int failureThreshold, long openMs, Clock clock) {
        this.failureThreshold = failureThreshold;
        this.openMs = openMs;
        this.clock = clock;
    }

    public synchronized void beforeCall() {
        if (openedAt == null) {
            return;
        }
        long elapsedMs = Instant.now(clock).toEpochMilli() - openedAt.toEpochMilli();
        if (elapsedMs < openMs) {
            throw new CircuitBreakerOpenException("Account Service circuit breaker is open");
        }
        openedAt = null;
        failures = 0;
    }

    public synchronized void onSuccess() {
        failures = 0;
        openedAt = null;
    }

    public synchronized void onFailure() {
        failures++;
        if (failures >= failureThreshold) {
            openedAt = Instant.now(clock);
        }
    }

    public synchronized boolean isOpen() {
        return openedAt != null && Instant.now(clock).toEpochMilli() - openedAt.toEpochMilli() < openMs;
    }
}
