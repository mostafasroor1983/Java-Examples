package com.revolut.interview.p01_bank;

/**
 * Thrown by {@code Account.withdraw} when the balance is too low. Unchecked, and thrown before any state change,
 * so a failed withdrawal leaves the account exactly as it was.
 */
public final class InsufficientFundsException extends RuntimeException {
    public InsufficientFundsException(AccountId id, Money balance, Money requested) {
        super("account " + id.value() + " has " + balance.amount() + ", requested " + requested.amount());
    }
}
