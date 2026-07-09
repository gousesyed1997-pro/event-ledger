package com.example.eventledger.gateway.web;

import com.example.eventledger.gateway.events.EventService;
import com.example.eventledger.gateway.events.EventSubmission;
import com.example.eventledger.gateway.model.EventRecord;
import com.example.eventledger.gateway.model.EventRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class EventController {
    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @PostMapping("/events")
    public ResponseEntity<EventRecord> submit(@Valid @RequestBody EventRequest request, HttpServletRequest servletRequest) {
        String traceId = (String) servletRequest.getAttribute(TraceFilter.TRACE_HEADER);
        EventSubmission submission = eventService.submit(request, traceId);
        return ResponseEntity.status(submission.status()).body(submission.event());
    }

    @GetMapping("/events/{eventId}")
    public ResponseEntity<EventRecord> find(@PathVariable String eventId) {
        return eventService.find(eventId).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/events")
    public List<EventRecord> findByAccount(@RequestParam("account") String accountId) {
        return eventService.findByAccount(accountId);
    }
}
