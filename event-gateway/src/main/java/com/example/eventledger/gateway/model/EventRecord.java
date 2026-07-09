package com.example.eventledger.gateway.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;

public record EventRecord(
        String eventId,
        String accountId,
        EventType type,
        BigDecimal amount,
        String currency,
        Instant eventTimestamp,
        Map<String, Object> metadata,
        String status,
        Instant receivedAt,
        Instant appliedAt
) {
    public static EventRecord applied(EventRequest request) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        return new EventRecord(
                request.eventId(),
                request.accountId(),
                request.type(),
                request.amount(),
                request.currency(),
                request.eventTimestamp(),
                request.metadata() == null ? Map.of() : Map.copyOf(request.metadata()),
                "APPLIED",
                now,
                now
        );
    }
}