package com.example.eventledger.gateway.observability;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class JsonLogger {
    private final ObjectMapper objectMapper;

    public JsonLogger(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void info(String traceId, String message, Map<String, Object> fields) {
        log("INFO", traceId, message, fields);
    }

    public void error(String traceId, String message, Map<String, Object> fields) {
        log("ERROR", traceId, message, fields);
    }

    private void log(String level, String traceId, String message, Map<String, Object> fields) {
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("timestamp", Instant.now().toString());
        event.put("level", level);
        event.put("service", "event-gateway");
        event.put("traceId", traceId);
        event.put("message", message);
        event.putAll(fields);
        try {
            System.out.println(objectMapper.writeValueAsString(event));
        } catch (JsonProcessingException e) {
            System.out.println("{\"level\":\"ERROR\",\"service\":\"event-gateway\",\"message\":\"failed to serialize log\"}");
        }
    }
}
