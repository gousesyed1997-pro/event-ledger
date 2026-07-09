package com.example.eventledger.account.ledger;

import com.example.eventledger.account.model.TransactionRequest;
import com.example.eventledger.account.model.TransactionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class AccountLedgerTest {
    @Autowired
    AccountLedger ledger;

    @Autowired
    TransactionRepository transactionRepository;

    @BeforeEach
    void setUp() {
        transactionRepository.deleteAll();
    }

    @Test
    void computesBalanceRegardlessOfArrivalOrderAndListsChronologically() {
        ledger.apply(request("evt-2", TransactionType.DEBIT, "25.00", "2026-05-15T15:00:00Z"));
        ledger.apply(request("evt-1", TransactionType.CREDIT, "100.00", "2026-05-15T14:00:00Z"));
        ledger.apply(request("evt-3", TransactionType.CREDIT, "10.00", "2026-05-15T16:00:00Z"));

        assertThat(ledger.balance("acct-123")).isPresent()
                .get()
                .extracting(balance -> balance.balance().stripTrailingZeros())
                .isEqualTo(new BigDecimal("85").stripTrailingZeros());

        assertThat(ledger.details("acct-123")).isPresent()
                .get()
                .extracting(details -> details.recentTransactions().stream().map(transaction -> transaction.eventId()).toList())
                .isEqualTo(List.of("evt-1", "evt-2", "evt-3"));
    }

    @Test
    void duplicateEventDoesNotChangeBalance() {
        TransactionRequest request = request("evt-1", TransactionType.CREDIT, "100.00", "2026-05-15T14:00:00Z");

        ledger.apply(request);
        ledger.apply(request);

        assertThat(ledger.balance("acct-123")).isPresent()
                .get()
                .extracting(balance -> balance.balance().stripTrailingZeros())
                .isEqualTo(new BigDecimal("100").stripTrailingZeros());
        assertThat(ledger.details("acct-123")).isPresent()
                .get()
                .extracting(details -> details.recentTransactions())
                .asList()
                .hasSize(1);
    }

    private TransactionRequest request(String eventId, TransactionType type, String amount, String timestamp) {
        return new TransactionRequest(
                eventId,
                "acct-123",
                type,
                new BigDecimal(amount),
                "USD",
                Instant.parse(timestamp),
                Map.of("source", "test")
        );
    }
}