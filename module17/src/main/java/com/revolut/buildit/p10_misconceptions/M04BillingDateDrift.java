package com.revolut.buildit.p10_misconceptions;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Misconception 4: "The next billing (الفوترة) date is the previous billing date plus one month."
 *
 * <p><b>Why it fails:</b> {@code plusMonths} clamps to the end of shorter months: Jan 31 + 1 month = Feb 28.
 * Chaining from there gives Mar 28, Apr 28, ...: a customer who subscribed on the 31st is billed on the 28th
 * forever (the date drifts and never recovers).
 *
 * <p><b>Fix:</b> keep the ANCHOR date (start of the subscription) and compute the n-th date as
 * {@code anchor.plusMonths(n)}: Feb 28, Mar 31, Apr 30, May 31.
 *
 * <p><b>Takeaway:</b> derive each period from the anchor, never from the previous period.
 */
public final class M04BillingDateDrift {
    private M04BillingDateDrift() {
    }

    /** BAD. */
    public static List<LocalDate> badSchedule(LocalDate start, int periods) {
        List<LocalDate> out = new ArrayList<>();
        LocalDate d = start;
        for (int i = 0; i < periods; i++) {
            d = d.plusMonths(1);
            out.add(d);
        }
        return out;
    }

    /** GOOD. */
    public static List<LocalDate> goodSchedule(LocalDate anchor, int periods) {
        List<LocalDate> out = new ArrayList<>();
        for (int n = 1; n <= periods; n++) {
            out.add(anchor.plusMonths(n));
        }
        return out;
    }
}
