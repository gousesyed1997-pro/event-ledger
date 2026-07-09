package com.example.eventledger.gateway.web;

import com.example.eventledger.gateway.model.ErrorResponse;
import com.example.eventledger.gateway.remote.AccountServiceUnavailableException;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorResponse> validation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        List<String> messages = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + " " + error.getDefaultMessage())
                .toList();
        return error(HttpStatus.BAD_REQUEST, "Validation failed", messages, request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ErrorResponse> unreadable(HttpMessageNotReadableException ex, HttpServletRequest request) {
        String message = "Request body is invalid";
        if (ex.getCause() instanceof InvalidFormatException invalidFormatException
                && invalidFormatException.getTargetType().isEnum()) {
            message = "type must be CREDIT or DEBIT";
        }
        return error(HttpStatus.BAD_REQUEST, "Validation failed", List.of(message), request);
    }

    @ExceptionHandler(AccountServiceUnavailableException.class)
    ResponseEntity<ErrorResponse> accountUnavailable(AccountServiceUnavailableException ex, HttpServletRequest request) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "Account Service unavailable", List.of(ex.getMessage()), request);
    }

    private ResponseEntity<ErrorResponse> error(HttpStatus status, String error, List<String> messages, HttpServletRequest request) {
        String traceId = (String) request.getAttribute(TraceFilter.TRACE_HEADER);
        return ResponseEntity.status(status).body(new ErrorResponse(Instant.now(), status.value(), error, messages, traceId));
    }
}
