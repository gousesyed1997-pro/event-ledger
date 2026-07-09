package com.example.eventledger.gateway.web;

import com.example.eventledger.gateway.events.EventService;
import com.example.eventledger.gateway.model.HealthResponse;
import com.example.eventledger.gateway.observability.MetricsRegistry;
import com.example.eventledger.gateway.remote.SimpleCircuitBreaker;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@RestController
public class OperationalController {
    private final EventService eventService;
    private final MetricsRegistry metrics;
    private final SimpleCircuitBreaker circuitBreaker;

    public OperationalController(EventService eventService, MetricsRegistry metrics, SimpleCircuitBreaker circuitBreaker) {
        this.eventService = eventService;
        this.metrics = metrics;
        this.circuitBreaker = circuitBreaker;
    }

    @GetMapping("/health")
    public HealthResponse health() {
        return new HealthResponse("UP", "event-gateway", Instant.now(), Map.of(
                "database", "h2",
                "events", eventService.eventCount(),
                "accountServiceCircuitOpen", circuitBreaker.isOpen()
        ));
    }

    @GetMapping("/metrics")
    public Map<String, Object> metrics() {
        return metrics.snapshot();
    }
}