package com.example.eventledger.gateway.web;

import com.example.eventledger.gateway.model.AccountBalanceResponse;
import com.example.eventledger.gateway.remote.AccountClient;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AccountProxyController {
    private final AccountClient accountClient;

    public AccountProxyController(AccountClient accountClient) {
        this.accountClient = accountClient;
    }

    @GetMapping("/accounts/{accountId}/balance")
    public ResponseEntity<AccountBalanceResponse> balance(@PathVariable String accountId, HttpServletRequest request) {
        String traceId = (String) request.getAttribute(TraceFilter.TRACE_HEADER);
        return ResponseEntity.ok(accountClient.getBalance(accountId, traceId));
    }
}
