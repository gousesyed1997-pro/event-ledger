package com.example.eventledger.account.ledger;

import com.example.eventledger.account.model.AccountDetailsResponse;
import com.example.eventledger.account.model.BalanceResponse;
import com.example.eventledger.account.model.TransactionRecord;
import com.example.eventledger.account.model.TransactionRequest;
import com.example.eventledger.account.model.TransactionType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class AccountLedger {
    private final TransactionRepository transactionRepository;

    public AccountLedger(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public synchronized TransactionRecord apply(TransactionRequest request) {
        Optional<TransactionRecord> existing = transactionRepository.findById(request.eventId());
        if (existing.isPresent()) {
            return existing.get();
        }

        TransactionRecord record = new TransactionRecord(
                request.eventId(),
                request.accountId(),
                request.type(),
                request.amount(),
                request.currency(),
                request.eventTimestamp(),
                request.metadata() == null ? Map.of() : new LinkedHashMap<>(request.metadata()),
                Instant.now()
        );

        return transactionRepository.saveAndFlush(record);
    }

    public Optional<BalanceResponse> balance(String accountId) {
        List<TransactionRecord> transactions = transactionRepository.findByAccountIdOrderByEventTimestampAscEventIdAsc(accountId);
        if (transactions.isEmpty()) {
            return Optional.empty();
        }
        BigDecimal balance = transactions.stream()
                .map(transaction -> transaction.type() == TransactionType.CREDIT
                        ? transaction.amount()
                        : transaction.amount().negate())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return Optional.of(new BalanceResponse(accountId, balance, transactions.get(0).currency()));
    }

    public Optional<AccountDetailsResponse> details(String accountId) {
        List<TransactionRecord> transactions = transactionRepository.findByAccountIdOrderByEventTimestampAscEventIdAsc(accountId);
        if (transactions.isEmpty()) {
            return Optional.empty();
        }
        BigDecimal balance = transactions.stream()
                .map(transaction -> transaction.type() == TransactionType.CREDIT
                        ? transaction.amount()
                        : transaction.amount().negate())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return Optional.of(new AccountDetailsResponse(
                accountId,
                balance,
                transactions.get(0).currency(),
                transactions
        ));
    }

    public Map<String, Object> diagnostics() {
        Map<String, Object> diagnostics = new HashMap<>();
        diagnostics.put("database", "h2");
        diagnostics.put("accounts", transactionRepository.countDistinctAccounts());
        diagnostics.put("transactions", transactionRepository.count());
        return diagnostics;
    }
}