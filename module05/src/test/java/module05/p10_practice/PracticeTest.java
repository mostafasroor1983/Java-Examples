package module05.p10_practice;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/** Acceptance tests for the module05 practice exercises. */
class PracticeTest {
    record PaymentRequest(String reference, BigDecimal amount) { }

    @Test
    void exercise1_composeWithWildcards() {
        Exercise1Validator<PaymentRequest> v =
                Exercise1Validator.<PaymentRequest, Object>on("reference", PaymentRequest::reference, Exercise1Validator.notNull())
                        .and(Exercise1Validator.on("reference", PaymentRequest::reference, Exercise1Validator.maxLength(10)))
                        .and(Exercise1Validator.on("amount", PaymentRequest::amount,
                                Exercise1Validator.<BigDecimal>of(a -> a != null && a.signum() > 0, "must be positive")));
        assertEquals(List.of(), v.validate(new PaymentRequest("INV-1", BigDecimal.TEN)));
        assertEquals(List.of("reference: is required", "amount: must be positive"), v.validate(new PaymentRequest(null, BigDecimal.ZERO)));
        assertEquals(List.of("reference: max 10 characters"), v.validate(new PaymentRequest("INVOICE-2024-0001", BigDecimal.ONE)));
    }

    @Test
    void exercise1_superTypeValidatorReusedForSubtype() {
        Exercise1Validator<CharSequence> noSpaces = Exercise1Validator.of(s -> !s.toString().contains(" "), "no spaces");
        Exercise1Validator<String> iban = Exercise1Validator.<String>of(s -> s.length() >= 15, "too short").and(noSpaces);
        assertEquals(List.of("too short", "no spaces"), iban.validate("DE 12"));
    }

    record Txn(long id, String description) { }

    private static String enc(Long k) {
        return Base64.getUrlEncoder().encodeToString(String.valueOf(k).getBytes());
    }

    private static Long dec(String c) {
        return Long.parseLong(new String(Base64.getUrlDecoder().decode(c)));
    }

    @Test
    void exercise2_keysetPagesAreStableUnderInserts() {
        List<Txn> all = new ArrayList<>();
        for (long i = 1; i <= 7; i++) all.add(new Txn(i, "t" + i));
        var p1 = Exercise2Page.paginate(all, Txn::id, PracticeTest::enc, PracticeTest::dec, Optional.empty(), 3);
        assertEquals(List.of(1L, 2L, 3L), p1.items().stream().map(Txn::id).toList());
        all.add(0, new Txn(0, "inserted before page 2 is fetched")); // would shift an OFFSET-based page
        var p2 = Exercise2Page.paginate(all, Txn::id, PracticeTest::enc, PracticeTest::dec, p1.nextCursor(), 3);
        assertEquals(List.of(4L, 5L, 6L), p2.items().stream().map(Txn::id).toList());
        var p3 = Exercise2Page.paginate(all, Txn::id, PracticeTest::enc, PracticeTest::dec, p2.nextCursor(), 3);
        assertEquals(List.of(7L), p3.items().stream().map(Txn::id).toList());
        assertTrue(p3.nextCursor().isEmpty(), "last page");
    }

    @Test
    void exercise2_mapKeepsCursorAndPageIsImmutable() {
        var page = Exercise2Page.paginate(List.of(new Txn(2, "b"), new Txn(1, "a"), new Txn(3, "c")), Txn::id,
                PracticeTest::enc, PracticeTest::dec, Optional.empty(), 2);
        Exercise2Page<String> dto = page.map(Txn::description);
        assertEquals(List.of("a", "b"), dto.items());
        assertEquals(page.nextCursor(), dto.nextCursor());
        assertThrows(UnsupportedOperationException.class, () -> dto.items().add("x"));
        assertThrows(IllegalArgumentException.class,
                () -> Exercise2Page.paginate(List.<Txn>of(), Txn::id, PracticeTest::enc, PracticeTest::dec, Optional.empty(), 0));
    }
}
