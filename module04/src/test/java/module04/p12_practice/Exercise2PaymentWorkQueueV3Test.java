package module04.p12_practice;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class Exercise2PaymentWorkQueueV3Test {
    @Test
    void exercise2_priorityThenFifo() {
//        var q = new Exercise2PaymentWorkQueueV3(100);
//        q.submit("n1", Exercise2PaymentWorkQueueV3.Priority.NORMAL);
//        q.submit("b1", Exercise2PaymentWorkQueueV3.Priority.BULK);
//        q.submit("u1", Exercise2PaymentWorkQueueV3.Priority.URGENT);
//        q.submit("n2", Exercise2PaymentWorkQueueV3.Priority.NORMAL);
//        q.submit("u2", Exercise2PaymentWorkQueueV3.Priority.URGENT);
//        assertEquals(List.of("u1", "u2", "n1", "n2", "b1"),
//                q.drainAll().stream().map(Exercise2PaymentWorkQueueV3.Task::paymentId).toList());
//
    }

    @Test
    void exercise2_backPressureAndConcurrentConsumers() throws Exception {
//        var small = new Exercise2PaymentWorkQueueV3(2);
//        assertTrue(small.submit("a", Exercise2PaymentWorkQueueV3.Priority.NORMAL));
//        assertTrue(small.submit("b", Exercise2PaymentWorkQueueV3.Priority.NORMAL));
//        assertFalse(small.submit("c", Exercise2PaymentWorkQueueV3.Priority.URGENT), "full");
//
//        var q = new Exercise2PaymentWorkQueueV3(10_000);
//        for (int i = 0; i < 5_000; i++) q.submit("p" + i, i % 3 == 0 ? Exercise2PaymentWorkQueueV3.Priority.URGENT : Exercise2PaymentWorkQueueV3.Priority.NORMAL);
//        Set<String> processed = ConcurrentHashMap.newKeySet();
//        ExecutorService consumers = Executors.newFixedThreadPool(4);
//        for (int c = 0; c < 4; c++) {
//            consumers.submit(() -> {
//                Exercise2PaymentWorkQueueV3.Task task;
//                while ((task = q.next(50, TimeUnit.MILLISECONDS)) != null) assertTrue(processed.add(task.paymentId()), "no duplicates");
//                return null;
//            });
//        }
//        consumers.shutdown();
//        assertTrue(consumers.awaitTermination(20, TimeUnit.SECONDS));
//        assertEquals(5_000, processed.size(), "every payment processed exactly once");
//        assertNull(q.next(1, TimeUnit.MILLISECONDS));
    }
}
