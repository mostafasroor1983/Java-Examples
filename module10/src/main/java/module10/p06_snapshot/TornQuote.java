package module10.p06_snapshot;

/**
 * BAD on purpose: bid and ask are each volatile, so each individual read is fresh, but a reader can see the NEW bid
 * with the OLD ask (or vice versa). With a widening move that can yield bid > ask, a crossed market, and a customer
 * quoted a price that never existed. Volatile gives visibility per field, not atomicity (الذرّية: تنفيذ العملية كوحدة لا تتجزأ) across fields.
 *
 * <p><b>Thread safety:</b> NO. The bid and the ask are each volatile, but {@code update} writes them one after the
 * other. A reader that runs in between gets the new bid with the old ask: a mixed (torn) quote. Fix: put both
 * values in one read-only object and replace that object in one step, like {@code QuoteBook} does.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code volatile}: writes become visible to other threads; it does not make {@code x++} atomic.</li>
 * </ul>
 */
public final class TornQuote {
    private volatile long bidMicros;
    private volatile long askMicros;

    public void update(long bid, long ask) {
        bidMicros = bid;  // a reader may run between these two writes
        askMicros = ask;
    }

    public long[] read() {
        return new long[]{bidMicros, askMicros};
    }
}
