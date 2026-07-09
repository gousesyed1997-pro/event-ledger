package com.example.eventledger.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "account-service")
public record AccountServiceProperties(
        String url,
        int timeoutMs,
        int maxAttempts,
        long backoffMs,
        int circuitBreakerFailureThreshold,
        long circuitBreakerOpenMs
) {
}
