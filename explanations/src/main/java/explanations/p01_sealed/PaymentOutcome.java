package explanations.p01_sealed;

/**
 * A sealed hierarchy (تسلسل مختوم: الأنواع الفرعية محددة مسبقاً) with exactly three permitted shapes. The compiler knows the full set, so a switch
 * without `default` is checked for exhaustiveness (شمولية: تغطية كل الحالات الممكنة): add a fourth outcome and every switch stops compiling
 * until it is handled. That is the whole point - the type system carries the business rule.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code sealed ... permits} (Java 17): only the listed types may extend/implement it, so a switch over it can be exhaustive.</li>
 * </ul>
 */
public sealed interface PaymentOutcome permits Success, Failure, Pending {
    String paymentId();
}
