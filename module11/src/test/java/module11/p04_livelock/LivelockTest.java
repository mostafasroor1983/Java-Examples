package module11.p04_livelock;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LivelockTest {

    @Test
    void tieBreakGuaranteesProgress() throws Exception {
        assertEquals(2, LivelockDemo.tieBreakGood(100_000));
    }

    @Test
    void politeWorkersMayStarve() throws Exception {
        // Livelock (انشغال بلا تقدّم: خيوط تتراجع لبعضها باستمرار) is probabilistic; we only assert the run terminates (bounded rounds) and never exceeds the work count.
        int completed = LivelockDemo.politeWorkersBad(1_000);
        assertTrue(completed >= 0 && completed <= 2);
    }
}
