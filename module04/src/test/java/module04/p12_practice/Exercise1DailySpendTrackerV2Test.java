package module04.p12_practice;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;


public class Exercise1DailySpendTrackerV2Test {

    @Test
    void exercise1_limitAndReleaseSingleThreaded() {
        var tracker = new Exercise1DailySpendTrackerV2();
        LocalDate day1 = LocalDate.of(2023, 10, 10);
        Exercise1DailySpendTrackerV2.Card c1 = new Exercise1DailySpendTrackerV2.Card("C1", BigDecimal.TEN, day1.plusDays(100));
        Exercise1DailySpendTrackerV2.Card c2 = new Exercise1DailySpendTrackerV2.Card("C2", BigDecimal.TEN, day1.plusDays(120));
        Exercise1DailySpendTrackerV2.Card c3 = new Exercise1DailySpendTrackerV2.Card("C3", BigDecimal.TEN, day1.plusDays(150));

        Exercise1DailySpendTrackerV2.Entry entry1 = new Exercise1DailySpendTrackerV2.Entry("ref1", new BigDecimal("1"), c1,
                Exercise1DailySpendTrackerV2.Side.CREDIT, day1);

        Exercise1DailySpendTrackerV2.Entry entry2 = new Exercise1DailySpendTrackerV2.Entry("ref2", new BigDecimal("1"), c1,
                Exercise1DailySpendTrackerV2.Side.DEBIT, day1.plusDays(3));

        tracker.tryAuthorize(entry1);
        tracker.tryAuthorize(entry2);

        Assertions.assertEquals(tracker.authorizationsMap.size(), 2);

        tracker.purgeBefore(day1.plusDays(1));
        Assertions.assertEquals(tracker.authorizationsMap.size(), 1);

        tracker.release(entry1);
        Assertions.assertEquals(tracker.authorizationsMap.size(), 2);

    }
}
