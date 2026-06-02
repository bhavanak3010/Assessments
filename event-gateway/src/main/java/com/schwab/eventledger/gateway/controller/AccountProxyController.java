package com.schwab.eventledger.gateway.controller;

import com.schwab.eventledger.gateway.dto.AccountBalanceResponse;
import com.schwab.eventledger.gateway.service.AccountClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/accounts")
public class AccountProxyController {

    private final AccountClient accountClient;

    public AccountProxyController(AccountClient accountClient) {
        this.accountClient = accountClient;
    }

    @GetMapping("/{accountId}/balance")
    public AccountBalanceResponse getBalance(@PathVariable("accountId") String accountId) {
        return accountClient.getBalance(accountId);
    }
}
