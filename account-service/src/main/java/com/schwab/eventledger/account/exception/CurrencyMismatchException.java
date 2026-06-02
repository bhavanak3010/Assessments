package com.schwab.eventledger.account.exception;

public class CurrencyMismatchException extends RuntimeException {

    public CurrencyMismatchException(String accountId, String expected, String actual) {
        super("Account " + accountId + " uses " + expected + " and cannot accept " + actual + " transactions");
    }
}
