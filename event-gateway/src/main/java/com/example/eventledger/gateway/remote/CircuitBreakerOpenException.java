package com.example.eventledger.gateway.remote;

public class CircuitBreakerOpenException extends AccountServiceUnavailableException {
    public CircuitBreakerOpenException(String message) {
        super(message);
    }
}
