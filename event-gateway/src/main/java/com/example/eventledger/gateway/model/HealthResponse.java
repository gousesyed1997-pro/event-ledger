package com.example.eventledger.gateway.model;

import java.time.Instant;
import java.util.Map;

public record HealthResponse(String status, String service, Instant timestamp, Map<String, Object> diagnostics) {
}
