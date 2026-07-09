package com.example.eventledger.account.observability;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Component
public class MetricsRegistry {
    private final Map<String, AtomicLong> requestCounts = new ConcurrentHashMap<>();
    private final AtomicLong errors = new AtomicLong();

    public void incrementRequest(String endpoint) {
        requestCounts.computeIfAbsent(endpoint, ignored -> new AtomicLong()).incrementAndGet();
    }

    public void incrementError() {
        errors.incrementAndGet();
    }

    public Map<String, Object> snapshot() {
        return Map.of(
                "requestCountByEndpoint", requestCounts.entrySet().stream()
                        .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().get())),
                "errorCount", errors.get()
        );
    }
}
