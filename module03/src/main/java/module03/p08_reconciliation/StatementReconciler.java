package module03.p08_reconciliation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * End-of-day (نهاية يوم العمل المصرفي حيث تُغلق الأرصدة وتُجرى التسويات) reconciliation (المطابقة: مقارنة سجلاتنا بكشف البنك): compare what OUR ledger (دفتر الأستاذ: السجل المحاسبي للقيود) says happened with what the bank / scheme statement says.
 *
 * <p>Algorithm: index the statement lines (كشف الحساب) by reference in a {@link HashMap} (O(n)), then walk the ledger once
 * (O(m)). Overall O(n + m) instead of the naive O(n x m) nested loop, which matters for millions of lines per day.
 * Duplicates on either side are reported explicitly because they usually mean double booking or a re-sent file.
 *
 * <p>Results keep ledger order ({@link LinkedHashMap}) so reports are stable for auditors (التدقيق); the per-status summary
 * uses an {@link EnumMap} (array-backed, ordered by enum declaration, faster than HashMap for enum keys).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code putIfAbsent(k, v) != null}: detects a duplicate key while indexing.</li>
 *   <li>{@code merge(status, 1, Integer::sum)}: count per status.</li>
 *   <li>{@code Collections.unmodifiableMap(map)}: read-only view handed to callers.</li>
 * </ul>
 */

// Before starting Reconcilation we have to consider one of the sources is the source of truth and the Ledger.
public final class StatementReconciler {

    public enum Status {MATCHED, AMOUNT_MISMATCH, MISSING_IN_STATEMENT, UNEXPECTED_IN_STATEMENT, DUPLICATE}

    public record Line(String reference, BigDecimal amount, String currency) {
        public Line {
            Objects.requireNonNull(reference, "reference");
            Objects.requireNonNull(amount, "amount");
            Objects.requireNonNull(currency, "currency");
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Line line)) return false;
            return Objects.equals(currency, line.currency) &&
                    Objects.equals(reference, line.reference) &&
                    amount.compareTo(line.amount) == 0;
        }

        @Override
        public int hashCode() {
            return Objects.hash(reference, amount, currency);
        }
    }

    public record Break(String reference, Status status, Line ledger, Line statement) {

    }

    public record Report(Map<String, Break> results, EnumMap<Status, Integer> summary) {
        public boolean isFullyReconciled() {
            return results.values()
                    .stream()
                    .allMatch(b -> b.status() == Status.MATCHED);
        }

        public List<Break> unmatchedList() {
            return results.values()
                    .stream()
                    .filter(b -> b.status() != Status.MATCHED)
                    .toList();
        }
    }

    public Report reconcileOld(List<Line> ledger, List<Line> statement) {
        Map<String, Line> statementByRef = new HashMap<>(capacityFor(statement.size()));
        Map<String, Break> results = new LinkedHashMap<>();

        for (Line s : statement) {
            if (statementByRef.putIfAbsent(s.reference(), s) != null) {
                results.put("STMT-DUP:" + s.reference(), new Break(s.reference(), Status.DUPLICATE, null, s));
            }
        }
        for (Line l : ledger) {
            if (results.containsKey(l.reference())) {
                results.put("LEDGER-DUP:" + l.reference(), new Break(l.reference(), Status.DUPLICATE, l, null));
                continue;
            }
            Line s = statementByRef.remove(l.reference()); // remove: what is left afterwards is "unexpected"
            Status status;
            if (s == null) status = Status.MISSING_IN_STATEMENT;
            else if (!l.currency().equals(s.currency()) || l.amount().compareTo(s.amount()) != 0)
                status = Status.AMOUNT_MISMATCH;
            else status = Status.MATCHED; // compareTo, not equals: 10.0 and 10.00 are the same amount
            results.put(l.reference(), new Break(l.reference(), status, l, s));
        }
        statementByRef.values().forEach(s ->
                results.put(s.reference(), new Break(s.reference(), Status.UNEXPECTED_IN_STATEMENT, null, s)));

        EnumMap<Status, Integer> summary = new EnumMap<>(Status.class);
        for (Status st : Status.values()) summary.put(st, 0);
        results.values().forEach(b -> summary.merge(b.status(), 1, Integer::sum));
        return new Report(Collections.unmodifiableMap(results), summary);
    }


    /**
     * Line: ref, amount, currency
     * Break: ref, status, ledger line, statement line
     * 1. same line in the same source => DUPLICATED.
     * 2. same line in both sources    => MATCHED
     * 3. same ref but differnet amount or currency => AMOUNT_MISMATCH
     * 4. only exist in the stmnt      => UNEXPECTED_IN_STATEMENT
     * 5. only in the ledeger          => MISSING_IN_STATEMENT
     **/

    public Report reconcile(List<Line> ledger, List<Line> statement) {
        Map<String, Break> results = new LinkedHashMap<>();
        EnumMap<Status, Integer> summary = new EnumMap<>(Status.class);

        Map<String, List<Line>> ledgerMap = ledger.stream()
                .collect(Collectors.groupingBy(Line::reference));

        Map<String, List<Line>> statementMap = statement.stream()
                .collect(Collectors.groupingBy(Line::reference));

        ledgerMap.entrySet()
                .forEach(entry -> {
                    String currRef = entry.getKey();
                    List<Line> currLedgerLines = entry.getValue();
                    List<Line> currStmntLines = statementMap.get(currRef);
                    if (currLedgerLines.size() > 1) {
                        if (Objects.nonNull(currStmntLines) && currLedgerLines.contains(currStmntLines.get(0))) {
                            results.computeIfAbsent(currRef, key ->
                                    new Break(currRef, Status.MATCHED, currLedgerLines.get(0), currStmntLines.get(0)));
                        } else
                            results.computeIfAbsent(currRef, key ->
                                    new Break(currRef, Status.DUPLICATE, currLedgerLines.get(0), null));
                    } else if (currLedgerLines.size() == 1) {
                        // We have only one ledger line
                        if (Objects.isNull(currStmntLines) || currStmntLines.isEmpty()) {
                            results.computeIfAbsent(currRef, key ->
                                    new Break(currRef, Status.MISSING_IN_STATEMENT, currLedgerLines.get(0), null));
                        } else if (Objects.nonNull(currStmntLines) && currStmntLines.size() == 1) {
                            // both have one line
                            Line currLedgerLine = currLedgerLines.get(0);
                            Line currStmntLine = currStmntLines.get(0);
                            if (currLedgerLine.equals(currStmntLine)) {
                                results.computeIfAbsent(currRef, key ->
                                        new Break(currRef, Status.MATCHED, currLedgerLine, currStmntLine));
                            } else {
                                if (currLedgerLine.reference.equals(currLedgerLine.reference))
                                    results.computeIfAbsent(currRef, key ->
                                            new Break(currRef, Status.AMOUNT_MISMATCH, currLedgerLine, currStmntLine));
                            }
                        }
                    }
                });

        statementMap.entrySet()
                .stream()
                .forEach(entry -> {
                    String currRef = entry.getKey();
                    List<Line> currStmntLines = entry.getValue();
                    if (currStmntLines.size() > 1) {
                        results.computeIfAbsent(currRef, key ->
                                new Break(currRef, Status.DUPLICATE, null, currStmntLines.get(0)));
                    } else {
                        List<Line> currLedgerLines = ledgerMap.get(currRef);
                        if (currLedgerLines.isEmpty())
                            results.computeIfAbsent(currRef, key ->
                                    new Break(currRef, Status.UNEXPECTED_IN_STATEMENT, null, currStmntLines.get(0)));
                    }
                });

        results.values().forEach(b -> {
            summary.merge(b.status, 1, Integer::sum);
        });

        return new Report(results, summary);
    }

    /**
     * Pre-size so a known number of entries never triggers a resize (see HashMapInternals.capacityFor).
     */
    private static int capacityFor(int expected) {
        return (int) Math.ceil(expected / 0.75) + 1;
    }

    /**
     * Convenience for reports.
     */
    public static List<String> describe(Report r) {
        List<String> out = new ArrayList<>();
        r.unmatchedList().forEach(b -> out.add(b.status() + " " + b.reference()));
        return out;
    }
}
