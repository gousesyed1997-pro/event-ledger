package com.example.eventledger.account.model;

import java.math.BigDecimal;
import java.util.List;


public record AccountDetailsResponse(
        String accountId,
        BigDecimal balance,
        String currency,
        List<TransactionRecord> recentTransactions
) {
}
