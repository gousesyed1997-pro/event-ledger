package com.example.eventledger.account.ledger;

import com.example.eventledger.account.model.TransactionRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface TransactionRepository extends JpaRepository<TransactionRecord, String> {
    List<TransactionRecord> findByAccountIdOrderByEventTimestampAscEventIdAsc(String accountId);

    @Query("select count(distinct t.accountId) from TransactionRecord t")
    long countDistinctAccounts();
}