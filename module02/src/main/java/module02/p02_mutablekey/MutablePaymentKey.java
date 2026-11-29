package module02.p02_mutablekey;

import java.util.Objects;

/**
 * BAD: mutable (قابل للتغيير بعد الإنشاء) object used as a HashMap key. Mutating after insertion orphans (يتيم: متروك بلا مالك أو متابعة) the entry.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Objects.hash(...)}: easy {@code hashCode}; allocates an array on every call.</li>
 * </ul>
 */
public class MutablePaymentKey {
    private String merchantId;
    private String orderId;

    public MutablePaymentKey(String merchantId, String orderId) {
        this.merchantId = merchantId;
        this.orderId = orderId;
    }

    public void setOrderId(String orderId) {
        this.orderId = orderId;
    }

    public void setMerchantId(String merchantId) {
        this.merchantId = merchantId;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof MutablePaymentKey)) return false;
        MutablePaymentKey k = (MutablePaymentKey) o;
        return merchantId.equals(k.merchantId) && orderId.equals(k.orderId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(merchantId, orderId);
    }
}
