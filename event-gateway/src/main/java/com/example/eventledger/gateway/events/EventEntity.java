package com.example.eventledger.gateway.events;

import com.example.eventledger.gateway.model.EventRecord;
import com.example.eventledger.gateway.model.EventType;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

@Entity
@Table(name = "events")
public class EventEntity {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Object>> METADATA_TYPE = new TypeReference<>() {
    };

    @Id
    @Column(nullable = false, unique = true)
    private String eventId;

    @Column(nullable = false)
    private String accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EventType type;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private String currency;

    @Column(nullable = false)
    private Instant eventTimestamp;

    @Column(columnDefinition = "TEXT")
    private String metadata;

    @Column(nullable = false)
    private String status;

    @Column(nullable = false)
    private Instant receivedAt;

    @Column(nullable = false)
    private Instant appliedAt;

    protected EventEntity() {
    }

    private EventEntity(EventRecord record) {
        this.eventId = record.eventId();
        this.accountId = record.accountId();
        this.type = record.type();
        this.amount = record.amount();
        this.currency = record.currency();
        this.eventTimestamp = record.eventTimestamp();
        this.metadata = writeMetadata(record.metadata());
        this.status = record.status();
        this.receivedAt = record.receivedAt();
        this.appliedAt = record.appliedAt();
    }

    public static EventEntity fromRecord(EventRecord record) {
        return new EventEntity(record);
    }

    public EventRecord toRecord() {
        return new EventRecord(
                eventId,
                accountId,
                type,
                amount,
                currency,
                eventTimestamp,
                readMetadata(metadata),
                status,
                receivedAt,
                appliedAt
        );
    }

    private static String writeMetadata(Map<String, Object> metadata) {
        try {
            return OBJECT_MAPPER.writeValueAsString(metadata == null ? Map.of() : metadata);
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("Could not write event metadata", ex);
        }
    }

    private static Map<String, Object> readMetadata(String metadata) {
        if (metadata == null || metadata.isBlank()) {
            return Map.of();
        }
        try {
            return OBJECT_MAPPER.readValue(metadata, METADATA_TYPE);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not read event metadata", ex);
        }
    }
}