package com.example.eventledger.account.web;

import com.example.eventledger.account.ledger.AccountLedger;
import com.example.eventledger.account.model.AccountDetailsResponse;
import com.example.eventledger.account.model.BalanceResponse;
import com.example.eventledger.account.model.HealthResponse;
import com.example.eventledger.account.model.TransactionRecord;
import com.example.eventledger.account.model.TransactionRequest;
import com.example.eventledger.account.observability.JsonLogger;
import com.example.eventledger.account.observability.MetricsRegistry;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@RestController
public class AccountController {
    private final AccountLedger ledger;
    private final MetricsRegistry metrics;
    private final JsonLogger logger;

    public AccountController(AccountLedger ledger, MetricsRegistry metrics, JsonLogger logger) {
        this.ledger = ledger;
        this.metrics = metrics;
        this.logger = logger;
    }

    @PostMapping("/accounts/{accountId}/transactions")
    public ResponseEntity<TransactionRecord> apply(
            @PathVariable String accountId,
            @Valid @RequestBody TransactionRequest request,
            HttpServletRequest servletRequest) {
        if (!accountId.equals(request.accountId())) {
            throw new IllegalArgumentException("Path accountId must match request accountId");
        }
        String traceId = (String) servletRequest.getAttribute(TraceFilter.TRACE_HEADER);
        TransactionRecord record = ledger.apply(request);
        logger.info(traceId, "transaction applied", Map.of(
                "eventId", record.eventId(),
                "accountId", record.accountId(),
                "type", record.type().name(),
                "amount", record.amount()
        ));
        return ResponseEntity.ok(record);
    }

    @GetMapping("/accounts/{accountId}/balance")
    public ResponseEntity<BalanceResponse> balance(@PathVariable String accountId) {
        return ledger.balance(accountId).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/accounts/{accountId}")
    public ResponseEntity<AccountDetailsResponse> details(@PathVariable String accountId) {
        return ledger.details(accountId).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/health")
    public HealthResponse health() {
        return new HealthResponse("UP", "account-service", Instant.now(), ledger.diagnostics());
    }

    @GetMapping("/metrics")
    public Map<String, Object> metrics() {
        return metrics.snapshot();
    }
}
