package com.example.eventledger.gateway.model;

import java.math.BigDecimal;

public record AccountBalanceResponse(String accountId, BigDecimal balance, String currency) {
}
