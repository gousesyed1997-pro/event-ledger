package com.example.eventledger.gateway.events;

import com.example.eventledger.gateway.model.EventRecord;
import com.example.eventledger.gateway.model.EventRequest;
import com.example.eventledger.gateway.observability.JsonLogger;
import com.example.eventledger.gateway.remote.AccountClient;
import com.example.eventledger.gateway.remote.AccountServiceUnavailableException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class EventService {
    private final EventStore eventStore;
    private final AccountClient accountClient;
    private final JsonLogger logger;

    public EventService(EventStore eventStore, AccountClient accountClient, JsonLogger logger) {
        this.eventStore = eventStore;
        this.accountClient = accountClient;
        this.logger = logger;
    }

    public synchronized EventSubmission submit(EventRequest request, String traceId) {
        Optional<EventRecord> existing = eventStore.findById(request.eventId());
        if (existing.isPresent()) {
            logger.info(traceId, "duplicate event ignored", Map.of("eventId", request.eventId()));
            return new EventSubmission(existing.get(), HttpStatus.OK);
        }

        accountClient.applyTransaction(request, traceId);
        EventRecord saved = eventStore.saveIfAbsent(EventRecord.applied(request));
        logger.info(traceId, "event stored", Map.of("eventId", saved.eventId(), "accountId", saved.accountId()));
        return new EventSubmission(saved, HttpStatus.CREATED);
    }

    public Optional<EventRecord> find(String eventId) {
        return eventStore.findById(eventId);
    }

    public List<EventRecord> findByAccount(String accountId) {
        return eventStore.findByAccount(accountId);
    }

    public long eventCount() {
        return eventStore.count();
    }
}
