package com.schwab.eventledger.account.service.impl;

import com.schwab.eventledger.account.dto.AccountResponse;
import com.schwab.eventledger.account.dto.BalanceResponse;
import com.schwab.eventledger.account.dto.TransactionRequest;
import com.schwab.eventledger.account.dto.TransactionResponse;
import com.schwab.eventledger.account.exception.AccountNotFoundException;
import com.schwab.eventledger.account.exception.CurrencyMismatchException;
import com.schwab.eventledger.account.model.Account;
import com.schwab.eventledger.account.model.AccountTransaction;
import com.schwab.eventledger.account.repository.AccountRepository;
import com.schwab.eventledger.account.repository.AccountTransactionRepository;
import com.schwab.eventledger.account.service.AccountService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AccountServiceImpl implements AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountServiceImpl.class);
    private final AccountRepository accountRepository;
    private final AccountTransactionRepository transactionRepository;
    private final Counter appliedCounter;
    private final Counter duplicateCounter;

    public AccountServiceImpl(AccountRepository accountRepository,
                              AccountTransactionRepository transactionRepository,
                              MeterRegistry meterRegistry) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.appliedCounter = Counter.builder("account.transactions.applied")
                .description("Transactions applied to account balances")
                .register(meterRegistry);
        this.duplicateCounter = Counter.builder("account.transactions.duplicates")
                .description("Duplicate transactions ignored by event id")
                .register(meterRegistry);
    }

    @Override
    @Transactional
    public TransactionResponse applyTransaction(String accountId, TransactionRequest request) {
        return transactionRepository.findByEventId(request.eventId())
                .map(existing -> {
                    duplicateCounter.increment();
                    return toResponse(existing, true);
                })
                .orElseGet(() -> applyNewTransaction(accountId, request));
    }

    private TransactionResponse applyNewTransaction(String accountId, TransactionRequest request) {
        Account account = accountRepository.findById(accountId)
                .orElseGet(() -> accountRepository.save(new Account(accountId, request.currency())));

        if (!account.getCurrency().equals(request.currency())) {
            throw new CurrencyMismatchException(accountId, account.getCurrency(), request.currency());
        }

        AccountTransaction transaction = new AccountTransaction(
                request.eventId(),
                accountId,
                request.type(),
                request.amount(),
                request.currency(),
                request.eventTimestamp()
        );

        try {
            account.apply(request.type(), request.amount());
            AccountTransaction saved = transactionRepository.save(transaction);
            appliedCounter.increment();
            log.info("Applied transaction eventId={} accountId={} type={} amount={}",
                    request.eventId(), accountId, request.type(), request.amount());
            return toResponse(saved, false);
        } catch (DataIntegrityViolationException race) {
            duplicateCounter.increment();
            return transactionRepository.findByEventId(request.eventId())
                    .map(existing -> toResponse(existing, true))
                    .orElseThrow(() -> race);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public BalanceResponse getBalance(String accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));
        return new BalanceResponse(account.getAccountId(), account.getBalance(), account.getCurrency(), account.getUpdatedAt());
    }

    @Override
    @Transactional(readOnly = true)
    public AccountResponse getAccount(String accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));
        List<TransactionResponse> recentTransactions = transactionRepository
                .findByAccountIdOrderByEventTimestampDesc(accountId, PageRequest.of(0, 10))
                .stream()
                .map(transaction -> toResponse(transaction, false))
                .toList();
        return new AccountResponse(account.getAccountId(), account.getBalance(), account.getCurrency(),
                account.getUpdatedAt(), recentTransactions);
    }

    private TransactionResponse toResponse(AccountTransaction transaction, boolean duplicate) {
        return new TransactionResponse(
                transaction.getEventId(),
                transaction.getAccountId(),
                transaction.getType(),
                transaction.getAmount(),
                transaction.getCurrency(),
                transaction.getEventTimestamp(),
                transaction.getCreatedAt(),
                duplicate
        );
    }
}
