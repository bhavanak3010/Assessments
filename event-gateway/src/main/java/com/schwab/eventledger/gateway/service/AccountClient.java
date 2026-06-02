package com.schwab.eventledger.gateway.service;

import com.schwab.eventledger.gateway.dto.AccountBalanceResponse;
import com.schwab.eventledger.gateway.dto.AccountTransactionRequest;
import com.schwab.eventledger.gateway.dto.AccountTransactionResponse;

public interface AccountClient {

    AccountTransactionResponse applyTransaction(String accountId, AccountTransactionRequest request);

    AccountBalanceResponse getBalance(String accountId);
}
