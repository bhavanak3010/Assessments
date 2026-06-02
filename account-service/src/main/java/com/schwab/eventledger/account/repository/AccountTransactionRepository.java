package com.schwab.eventledger.account.repository;

import com.schwab.eventledger.account.model.AccountTransaction;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AccountTransactionRepository extends JpaRepository<AccountTransaction, Long> {

    Optional<AccountTransaction> findByEventId(String eventId);

    List<AccountTransaction> findByAccountIdOrderByEventTimestampAsc(String accountId);

    List<AccountTransaction> findByAccountIdOrderByEventTimestampDesc(String accountId, Pageable pageable);
}
