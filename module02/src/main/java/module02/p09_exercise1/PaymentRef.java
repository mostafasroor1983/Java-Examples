package module02.p09_exercise1;

/**
 * BUGGY key: equals() compares merchant (التاجر)+order, hashCode() is inherited from Object.
 * The ledger (دفتر الأستاذ: السجل المحاسبي للقيود) "loses" payments on lookup even though they were stored.
 * 2 equals objects will have different hashCode => inconsistency => loses payment on lookup
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code instanceof Type t} (Java 16): tests and casts in one step; {@code t} is only in scope where the test is true.</li>
 * </ul>
 */
public final class PaymentRef {
    private final String merchantId;
    private final String orderId;

    public PaymentRef(String merchantId, String orderId) {
        this.merchantId = merchantId;
        this.orderId = orderId;
    }

    public String merchantId() {
        return merchantId;
    }

    public String orderId() {
        return orderId;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof PaymentRef p)) return false;
        return merchantId.equals(p.merchantId) && orderId.equals(p.orderId);
    }
    // BUG: no hashCode()
}
