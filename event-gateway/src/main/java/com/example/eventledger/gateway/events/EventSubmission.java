package com.example.eventledger.gateway.events;

import com.example.eventledger.gateway.model.EventRecord;
import org.springframework.http.HttpStatus;

public record EventSubmission(EventRecord event, HttpStatus status) {
}
