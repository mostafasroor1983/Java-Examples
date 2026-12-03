package module01.p13_misconceptions;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;

/**
 * Misconception 6: "Dependency inversion (عكس الاعتماديات: الاعتماد على التجريدات) just means adding an interface."
 *
 * <p><b>Why it fails:</b> the dependency that hurts most is often hidden inside the method: {@code LocalDate.now()},
 * {@code new HttpClient()}, a static singleton. The class "has interfaces" but still cannot be tested for a
 * Saturday without waiting for Saturday, and its result changes with the server's time zone.
 *
 * <p><b>Fix:</b> pass the dependency in (here a {@link Clock}). Production uses {@code Clock.systemUTC()};
 * tests use {@code Clock.fixed(...)}.
 *
 * <p><b>Takeaway:</b> DIP is about who creates the dependency. If the class calls {@code new} or a static
 * global for something with side effects (أثر جانبي: تغيير حالة خارج الدالة) or time, it is not inverted.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Clock.fixed(instant, zone)}: a clock that always returns the same instant; ideal for tests.</li>
 *   <li>{@code LocalDate.now(clock)}: today according to the given clock, not the machine.</li>
 * </ul>
 */
public final class M06HiddenDependencies {
    private M06HiddenDependencies() {
    }

    /** BAD: reads the real system clock; the weekend rule cannot be tested on demand. */
    public static final class BadSettlementCalendar {
        public boolean settlesToday() {
            DayOfWeek d = LocalDate.now().getDayOfWeek();
            return d != DayOfWeek.SATURDAY && d != DayOfWeek.SUNDAY;
        }
    }

    /** GOOD: the clock is injected, so tests decide what "today" is. */
    public static final class GoodSettlementCalendar {
        private final Clock clock;

        public GoodSettlementCalendar(Clock clock) {
            this.clock = clock;
        }

        public boolean settlesToday() {
            DayOfWeek d = LocalDate.now(clock).getDayOfWeek();
            return d != DayOfWeek.SATURDAY && d != DayOfWeek.SUNDAY;
        }
    }
}
