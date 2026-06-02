package com.schwab.eventledger.account.service;

import com.schwab.eventledger.account.dto.AccountResponse;
import com.schwab.eventledger.account.dto.BalanceResponse;
import com.schwab.eventledger.account.dto.TransactionRequest;
import com.schwab.eventledger.account.dto.TransactionResponse;

public interface AccountService {

    TransactionResponse applyTransaction(String accountId, TransactionRequest request);

    BalanceResponse getBalance(String accountId);

    AccountResponse getAccount(String accountId);
}
