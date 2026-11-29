package com.revolut.interview.p01_bank;

import java.util.Currency;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Account registry: open is idempotent-safe via putIfAbsent, lookup returns Optional.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code putIfAbsent(k, v)}: inserts only if absent; returns the existing value, or {@code null} if it inserted.</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 *   <li>{@code Optional.ofNullable(x)}: empty if {@code x} is {@code null}.</li>
 *   <li>{@code orElseThrow()}: the value, or {@code NoSuchElementException} (or your exception) if empty.</li>
 * </ul>
 */
public final class Bank {
    private final ConcurrentHashMap<AccountId, Account> accounts = new ConcurrentHashMap<>();

    public Account open(AccountId id, Currency currency) {
        Account created = new Account(id, currency);
        Account existing = accounts.putIfAbsent(id, created);
        if (existing != null) throw new IllegalStateException("account already exists: " + id.value());
        return created;
    }

    public Optional<Account> find(AccountId id) {
        return Optional.ofNullable(accounts.get(id));
    }

    public Account get(AccountId id) {
        return find(id).orElseThrow(() -> new IllegalArgumentException("unknown account: " + id.value()));
    }

    public int size() {
        return accounts.size();
    }
}
