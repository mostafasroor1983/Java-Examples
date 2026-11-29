# Approach 02 - Shopping Cart (`com.revolut.buildit.p04_shoppingcart`)

Requirements: add/update/remove lines, merged quantities, subtotal, discounts (percentage coupon, buy-N-get-1, free shipping), totals never negative.

Design
- `Line` record with `total()`; `LinkedHashMap` keeps insertion order for display.
- `Discount` is a functional interface (واجهة بدالة مجردة واحدة تُستخدم مع lambda) over an immutable (غير قابل للتغيير بعد الإنشاء) `Snapshot` so rules are pure and unit-testable; static factories (دالة إنشاء ثابتة بدل المنشئ) give the three built-ins.
- `totals()` applies all discounts, caps the total discount at subtotal + shipping, and rounds once (`HALF_EVEN`).
- All mutators `synchronized`: a cart belongs to one user but may be touched from several requests.

Trade-offs (مفاضلة بين مزايا وعيوب): stacking vs exclusive coupons, discount ordering (apply percentage before or after item promos), tax calculation, currency per cart,
persisting the cart (event-sourced vs snapshot (لقطة متسقة للحالة في لحظة واحدة)).

Tests: merge/update/remove, invalid quantity/price, composed discounts with exact pennies, free shipping threshold (حد يُطلق إجراءً عند تجاوزه), discount cap, empty cart has no shipping.

## Deeper dive
**Money rules.** Round once at the end (`HALF_EVEN`), never per line; percentage discounts on `BigDecimal`; the discount is capped so the
total is never negative. State the stacking policy explicitly, since interviewers probe it.
**Edge cases (حالة حدّية نادرة).** Quantity zero means remove; a price change after adding (a cart stores the price shown, but checkout must re-validate);
duplicate coupon application; currency mixing across lines (reject).
**Production.** Carts are per-user, low contention (تنافس الخيوط على المورد نفسه): optimistic versioning beats locks. Prices and promotions come from a pricing service
with an expiry, and checkout creates an immutable *order* with a payment idempotency key (مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة).
