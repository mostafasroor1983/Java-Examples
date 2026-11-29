package module07.p09_practice;

import java.time.LocalDate;
import java.time.Period;
import java.util.Set;

/**
 * Exercise 2 (sealed hierarchy (تسلسل مختوم: الأنواع الفرعية محددة مسبقاً) + pattern switch with guards) - KYC (اعرف عميلك: التحقق من هوية العميل) onboarding decision. Reference solution.
 *
 * <p>Rules (order matters: most severe first):
 * <ol>
 *   <li>Any applicant from a sanctioned country: REJECT.</li>
 *   <li>Individual under 18: REJECT.</li>
 *   <li>Individual who is a politically exposed person (PEP (شخص معرّض سياسياً يتطلب تدقيقاً إضافياً)): REVIEW (enhanced due diligence).</li>
 *   <li>Business with no registered beneficial owner (المالك المستفيد الحقيقي خلف الشركة), or a business younger than 1 year in a high-risk sector: REVIEW.</li>
 *   <li>Otherwise: APPROVE.</li>
 * </ol>
 * A guarded {@code case} per rule keeps each rule readable and the switch exhaustive (شمولية: تغطية كل الحالات الممكنة) (Java 21; Java 17 would need an
 * if/instanceof chain with no exhaustiveness check).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code sealed ... permits} (Java 17): only the listed types may extend/implement it, so a switch over it can be exhaustive.</li>
 *   <li>Pattern matching for switch (Java 21): {@code case Type t ->}; {@code when} adds a guard; no {@code default} needed for sealed types.</li>
 *   <li>Switch expression (Java 14): arrow cases, no fall-through, returns a value ({@code yield} inside a block).</li>
 *   <li>{@code List.of}/{@code Set.of}/{@code Map.of}: immutable (غير قابل للتغيير بعد الإنشاء); no {@code null}s; {@code Set.of}/{@code Map.of} reject duplicates and have no fixed order.</li>
 * </ul>
 */
public final class Exercise2KycDecision {
    private Exercise2KycDecision() {
    }

    public enum Decision { APPROVE, REVIEW, REJECT }

    public sealed interface Applicant permits Individual, Business {
        String country();
    }

    public record Individual(String name, LocalDate birthDate, String country, boolean pep) implements Applicant { }

    public record Business(String name, LocalDate incorporated, String country, String sector, int beneficialOwners)
            implements Applicant { }

    private static final Set<String> SANCTIONED = Set.of("KP", "IR");
    private static final Set<String> HIGH_RISK_SECTORS = Set.of("CRYPTO", "GAMBLING", "MONEY_SERVICES");

    public static Decision decide(Applicant applicant, LocalDate today) {
        return switch (applicant) {
            case Applicant a when SANCTIONED.contains(a.country()) -> Decision.REJECT;
            case Individual i when Period.between(i.birthDate(), today).getYears() < 18 -> Decision.REJECT;
            case Individual i when i.pep() -> Decision.REVIEW;
            case Individual i -> Decision.APPROVE;
            case Business b when b.beneficialOwners() == 0 -> Decision.REVIEW;
            case Business b when HIGH_RISK_SECTORS.contains(b.sector())
                    && Period.between(b.incorporated(), today).getYears() < 1 -> Decision.REVIEW;
            case Business b -> Decision.APPROVE;
        };
    }
}
