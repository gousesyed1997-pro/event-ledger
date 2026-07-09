package com.example.eventledger.gateway.remote;

import com.example.eventledger.gateway.model.AccountBalanceResponse;
import com.example.eventledger.gateway.model.EventRequest;

public interface AccountClient {
    void applyTransaction(EventRequest request, String traceId);

    AccountBalanceResponse getBalance(String accountId, String traceId);
}
