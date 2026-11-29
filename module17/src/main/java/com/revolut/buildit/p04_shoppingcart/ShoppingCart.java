package com.revolut.buildit.p04_shoppingcart;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Build It #2: cart with add/remove/update quantity, subtotal, composable discounts, totals never negative.
 * Thread-safe (آمن عند الاستخدام من عدة خيوط معاً) per cart (one user), discount rules are pure functions over an immutable (غير قابل للتغيير بعد الإنشاء) snapshot (لقطة متسقة للحالة في لحظة واحدة).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code BigDecimal.valueOf(double)}: uses the double's shortest text; {@code new BigDecimal(0.1)} keeps the binary error.</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code merge(k, v, fn)}: insert if absent, otherwise combine with the old value; ideal for counting and summing.</li>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable copies; reject {@code null}s.</li>
 *   <li>{@code reduce(identity, op)}: the identity must be neutral and {@code op} associative (تجميعي: طريقة تجميع العمليات لا تغيّر النتيجة) (required for parallel).</li>
 * </ul>
 */
public final class ShoppingCart {
    public record Line(String sku, String name, BigDecimal unitPrice, int quantity) {
        public BigDecimal total() {
            return Money.scale(unitPrice.multiply(BigDecimal.valueOf(quantity)));
        }
    }

    public record Snapshot(Map<String, Line> lines, String couponCode, BigDecimal subtotal) {
    }

    public record Totals(BigDecimal subtotal, BigDecimal discount, BigDecimal shipping, BigDecimal total) {
    }

    private final Map<String, Line> lines = new LinkedHashMap<>();
    private final List<Discount> discounts;
    private final BigDecimal shippingFee;
    private String couponCode = "";

    public ShoppingCart(List<Discount> discounts, BigDecimal shippingFee) {
        this.discounts = List.copyOf(discounts);
        this.shippingFee = Money.scale(shippingFee);
    }

    public synchronized void add(String sku, String name, BigDecimal unitPrice, int quantity) {
        requireQuantity(quantity);
        if (unitPrice == null || unitPrice.signum() < 0) throw new IllegalArgumentException("unit price must be >= 0");
        lines.merge(sku, new Line(sku, name, Money.scale(unitPrice), quantity),
                (old, add) -> new Line(sku, old.name(), old.unitPrice(), old.quantity() + add.quantity()));
    }

    public synchronized void updateQuantity(String sku, int quantity) {
        if (quantity < 0) throw new IllegalArgumentException("quantity must be >= 0");
        Line line = lines.get(sku);
        if (line == null) throw new IllegalArgumentException("not in cart: " + sku);
        if (quantity == 0) lines.remove(sku);
        else lines.put(sku, new Line(sku, line.name(), line.unitPrice(), quantity));
    }

    public synchronized boolean remove(String sku) {
        return lines.remove(sku) != null;
    }

    public synchronized void applyCoupon(String code) {
        this.couponCode = Objects.requireNonNullElse(code, "");
    }

    public synchronized Snapshot snapshot() {
        BigDecimal subtotal = lines.values().stream().map(Line::total).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Snapshot(Map.copyOf(lines), couponCode, Money.scale(subtotal));
    }

    public synchronized Totals totals() {
        Snapshot snap = snapshot();
        BigDecimal discount = BigDecimal.ZERO;
        BigDecimal shipping = lines.isEmpty() ? Money.scale(BigDecimal.ZERO) : shippingFee;
        for (Discount d : discounts) {
            BigDecimal amount = Money.scale(d.apply(snap));
            if (amount.signum() < 0) throw new IllegalStateException("discount must not be negative");
            discount = discount.add(amount);
        }
        // Discounts cannot exceed subtotal + shipping.
        BigDecimal cap = snap.subtotal().add(shipping);
        if (discount.compareTo(cap) > 0) discount = cap;
        BigDecimal total = cap.subtract(discount);
        return new Totals(snap.subtotal(), Money.scale(discount), shipping, Money.scale(total));
    }

    public synchronized int itemCount() {
        return lines.values().stream().mapToInt(Line::quantity).sum();
    }

    private static void requireQuantity(int q) {
        if (q <= 0) throw new IllegalArgumentException("quantity must be positive");
    }
}
