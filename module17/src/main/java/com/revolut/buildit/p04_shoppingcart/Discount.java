package com.revolut.buildit.p04_shoppingcart;

import java.math.BigDecimal;

/**
 * Pricing rule applied to a cart snapshot (لقطة متسقة للحالة في لحظة واحدة); returns the discount amount (>= 0).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code BigDecimal.divide}: pass a scale and {@code RoundingMode}, otherwise {@code 1/3} throws {@code ArithmeticException}.</li>
 *   <li>{@code BigDecimal.valueOf(double)}: uses the double's shortest text; {@code new BigDecimal(0.1)} keeps the binary error.</li>
 * </ul>
 */
@FunctionalInterface
public interface Discount {
    BigDecimal apply(ShoppingCart.Snapshot cart);

    static Discount percentageOff(String code, BigDecimal pct) {
        return cart -> cart.couponCode().equals(code) ? Money.scale(cart.subtotal().multiply(pct).divide(BigDecimal.valueOf(100))) : BigDecimal.ZERO;
    }

    /** Buy N of a SKU, get 1 free. */
    static Discount buyNGetOneFree(String sku, int n) {
        return cart -> {
            ShoppingCart.Line line = cart.lines().get(sku);
            if (line == null) return BigDecimal.ZERO;
            int free = line.quantity() / (n + 1);
            return Money.scale(line.unitPrice().multiply(BigDecimal.valueOf(free)));
        };
    }

    static Discount freeShippingOver(BigDecimal threshold, BigDecimal shipping) {
        return cart -> cart.subtotal().compareTo(threshold) >= 0 ? shipping : BigDecimal.ZERO;
    }
}
