package module03.p05_usecases;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * {@link HashMap}: O(1) average lookup by key. No ordering guarantees.
 *
 * <ol>
 *   <li><b>Index by id</b>: find an account by its id without scanning a list.</li>
 *   <li><b>Aggregate by key</b>: total spend per merchant (التاجر) with {@code merge}.</li>
 *   <li><b>Advanced - complement lookup ("two-sum")</b>:
 *   find two open invoices (فاتورة) that exactly match one incoming payment in O(n) instead of checking every pair in O(n^2).
 *   </li>
 *   <li><b>Advanced - multimap with a composite record key</b>: group transactions by (account, currency) with
 *   {@code computeIfAbsent}. A record key gets correct equals/hashCode for free.</li>
 * </ol>
 * Keys must have correct, stable {@code equals}/{@code hashCode} (module02).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code merge(k, v, BigDecimal::add)}: insert if absent, otherwise combine with the old value.</li>
 *   <li>{@code putIfAbsent(k, v)}: returns the existing value, or {@code null} if it inserted.</li>
 *   <li>{@code computeIfAbsent(k, f)}: creates the value only when the key is missing (multimap idiom).</li>
 *   <li>{@code Optional.ofNullable(map.get(k))}: turns a missing key into an empty Optional.</li>
 * </ul>
 */
public final class HashMapUseCases {
    private HashMapUseCases() {
    }

    public record Account(String id, String owner, BigDecimal balance) { }

    public record CardPayment(String merchant, BigDecimal amount) { }

    public record Invoice(String id, long amountCents) {
    }

    public record Posting(String account, String currency, long amountCents) { }

    /** Composite key: two fields, value semantics, immutable (غير قابل للتغيير بعد الإنشاء) - ideal for a map key. */
    public record AccountCurrency(String account, String currency) { }

    /** Use case 1: an in-memory index of accounts by id. */
    public static final class AccountDirectory {
        private final Map<String, Account> byId = new HashMap<>();

        public AccountDirectory(List<Account> accounts) {
            for (Account a : accounts) {
                if (byId.putIfAbsent(a.id(), a) != null) {
                    throw new IllegalArgumentException("duplicate account id " + a.id());
                }
            }
        }

        public Optional<Account> find(String id) {
            return Optional.ofNullable(byId.get(id)); // O(1) instead of a linear search
        }
    }

    /** Use case 2: sum of payment amounts per merchant. */
    public static Map<String, BigDecimal> spendPerMerchant(List<CardPayment> payments) {
        Map<String, BigDecimal> totals = new HashMap<>();
        for (CardPayment p : payments) {
            totals.merge(p.merchant(), p.amount(), BigDecimal::add); // insert or add, in one call
        }
        return totals;
    }

    /**
     * Use case 3: two different invoices whose amounts add up exactly to {@code paymentCents}, or empty.
     * For each invoice we ask "have I already seen the amount that completes it?".
     */
    public static Optional<List<Invoice>> matchTwoInvoices(List<Invoice> openInvoices, long paymentCents) {
        Map<Long, Invoice> seenByAmount = new HashMap<>();
        for (Invoice inv : openInvoices) {
            Invoice complement = seenByAmount.get(paymentCents - inv.amountCents());
            if (complement != null) {
                return Optional.of(List.of(complement, inv));
            }
            seenByAmount.putIfAbsent(inv.amountCents(), inv); // keep the earliest invoice for each amount
        }
        return Optional.empty();
    }

    /** Use case 4: postings (ترحيل: قيد يُسجَّل على حساب في الدفتر) grouped per (account, currency), each group in original order. */
    public static Map<AccountCurrency, List<Posting>> groupByAccountAndCurrency(List<Posting> postings) {
        Map<AccountCurrency, List<Posting>> groups = new HashMap<>();
        for (Posting p : postings) {

            // grouping based on 2 columns
            groups.computeIfAbsent(new AccountCurrency(p.account(), p.currency()), k -> new ArrayList<>()).add(p);
        }
        return groups;
    }
}
