package com.example.eventledger.account.web;

import com.example.eventledger.account.observability.JsonLogger;
import com.example.eventledger.account.observability.MetricsRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

@Component
public class TraceFilter extends OncePerRequestFilter {
    public static final String TRACE_HEADER = "X-Trace-Id";

    private final JsonLogger logger;
    private final MetricsRegistry metrics;

    public TraceFilter(JsonLogger logger, MetricsRegistry metrics) {
        this.logger = logger;
        this.metrics = metrics;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String traceId = request.getHeader(TRACE_HEADER);
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString();
        }
        response.setHeader(TRACE_HEADER, traceId);
        request.setAttribute(TRACE_HEADER, traceId);
        long start = System.nanoTime();
        try {
            filterChain.doFilter(request, response);
        } finally {
            long elapsedMs = (System.nanoTime() - start) / 1_000_000;
            metrics.incrementRequest(request.getMethod() + " " + request.getRequestURI());
            if (response.getStatus() >= 400) {
                metrics.incrementError();
            }
            logger.info(traceId, "request completed", Map.of(
                    "method", request.getMethod(),
                    "path", request.getRequestURI(),
                    "status", response.getStatus(),
                    "durationMs", elapsedMs
            ));
        }
    }
}
