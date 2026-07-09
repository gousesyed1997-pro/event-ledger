package com.example.eventledger.gateway.events;

import com.example.eventledger.gateway.model.EventRecord;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class EventStore {
    private final EventRepository eventRepository;

    public EventStore(EventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    public Optional<EventRecord> findById(String eventId) {
        return eventRepository.findById(eventId).map(EventEntity::toRecord);
    }

    @Transactional
    public EventRecord saveIfAbsent(EventRecord record) {
        Optional<EventRecord> existing = findById(record.eventId());
        if (existing.isPresent()) {
            return existing.get();
        }
        try {
            eventRepository.saveAndFlush(EventEntity.fromRecord(record));
            return findById(record.eventId()).orElse(record);
        } catch (DataIntegrityViolationException ex) {
            return findById(record.eventId()).orElseThrow(() -> ex);
        }
    }

    public List<EventRecord> findByAccount(String accountId) {
        return eventRepository.findByAccountIdOrderByEventTimestampAscEventIdAsc(accountId).stream()
                .map(EventEntity::toRecord)
                .toList();
    }

    public long count() {
        return eventRepository.count();
    }
}