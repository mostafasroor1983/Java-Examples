package module01.p12_practice;

import module01.p12_practice.Exercise1LoyaltyPoints.*;
import module01.p12_practice.Exercise2NotificationRouter.Channel;
import module01.p12_practice.Exercise2NotificationRouter.Router;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/** Acceptance tests for the module01 practice exercises. */
class PracticeTest {
    private static final LocalDate MONDAY = LocalDate.of(2024, 3, 4), SATURDAY = LocalDate.of(2024, 3, 9);

    @Test
    void exercise1_basePlusBestSingleBonusWithCap() {
        var engine = new Engine(List.of(new CategoryMultiplier(Category.TRAVEL, 2), new WeekendFlatBonus(50)), 1_000);
        assertEquals(new Award(42, "none"), engine.award(new Purchase(new BigDecimal("42.99"), Category.OTHER, MONDAY)));
        assertEquals(new Award(300, "x3 TRAVEL"), engine.award(new Purchase(new BigDecimal("100"), Category.TRAVEL, SATURDAY)),
                "bonuses do not stack: 200 travel bonus beats 50 weekend bonus");
        assertEquals(new Award(60, "weekend +50"), engine.award(new Purchase(BigDecimal.TEN, Category.FUEL, SATURDAY)));
        assertEquals(1_000, engine.award(new Purchase(new BigDecimal("5000"), Category.TRAVEL, MONDAY)).points(), "capped");
        assertThrows(IllegalArgumentException.class, () -> new Purchase(BigDecimal.ZERO, Category.OTHER, MONDAY));
    }

    @Test
    void exercise1_newRuleWithoutChangingTheEngine() {
        EarnRule groceriesTriple = new EarnRule() {
            public String name() { return "groceries promo"; }
            public long bonus(Purchase p) { return p.category() == Category.GROCERIES ? 99 : 0; }
        };
        var engine = new Engine(List.of(groceriesTriple), 500);
        assertEquals(new Award(109, "groceries promo"), engine.award(new Purchase(BigDecimal.TEN, Category.GROCERIES, MONDAY)));
    }

    record FakeChannel(String name, boolean intrusive, boolean works, List<String> sent) implements Channel {
        public boolean send(String customerId, String message) {
            if (!works) throw new IllegalStateException(name + " down");
            sent.add(name + ":" + customerId);
            return true;
        }
    }

    private static Router router(String isoInstant, List<String> sent, boolean smsWorks) {
        List<Channel> channels = List.of(new FakeChannel("sms", true, smsWorks, sent), new FakeChannel("push", true, true, sent),
                new FakeChannel("email", false, true, sent));
        return new Router(channels, Map.of("c-email-first", List.of("email", "sms")), List.of("sms", "push", "email"),
                Clock.fixed(Instant.parse(isoInstant), ZoneOffset.UTC));
    }

    @Test
    void exercise2_preferencesFallbackAndQuietHours() {
        List<String> sent = new ArrayList<>();
        assertEquals(Optional.of("sms"), router("2024-03-04T12:00:00Z", sent, true).notify("c1", "Paid 10 EUR"));
        assertEquals(Optional.of("push"), router("2024-03-04T12:00:00Z", sent, false).notify("c1", "x"), "SMS down -> next channel");
        assertEquals(Optional.of("email"), router("2024-03-04T23:30:00Z", sent, true).notify("c1", "x"), "quiet hours skip SMS and push");
        assertEquals(Optional.of("email"), router("2024-03-04T06:59:00Z", sent, true).notify("c1", "x"));
        assertEquals(Optional.of("sms"), router("2024-03-04T07:00:00Z", sent, true).notify("c1", "x"), "quiet hours end at 07:00");
        assertEquals(Optional.of("email"), router("2024-03-04T12:00:00Z", sent, true).notify("c-email-first", "x"));
    }

    @Test
    void exercise2_noChannelAvailable() {
        var r = new Router(List.of(), Map.of(), List.of("sms"), Clock.systemUTC());
        assertTrue(r.notify("c1", "x").isEmpty());
    }
}
