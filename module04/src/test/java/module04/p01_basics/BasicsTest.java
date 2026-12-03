package module04.p01_basics;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class BasicsTest {

    /**
     * Runs {@code task} {@code times} times on 16 threads and waits until all are done.
     */
    private static void manyThreads(int times, Runnable task) {
        try (ExecutorService pool = Executors.newFixedThreadPool(16)) {
            for (int i = 0; i < times; i++) {
                pool.submit(task);
            }
        }                                              // close() waits for every task
    }

    @Test
    void e01_mergeCountsCorrectlyFromManyThreads() {
        int countCalls = 1000;
        var counter = new E01ConcurrentHashMapBasics.MerchantCounter();
        manyThreads(countCalls, () -> counter.record("Coffee"));
        assertEquals(countCalls, counter.count("Coffee"), "no update lost");
        assertEquals(0, counter.count("Books"));

        //Not thread safe version
        manyThreads(countCalls, () -> counter.notThreadSafeRecord("Airlines"));
        assertNotEquals(countCalls, counter.count("Airlines"), "update has been lost");
        System.out.println("counter.count(\"Airlines\") : " + counter.count("Airlines"));
        assertTrue(counter.count("Airlines") < countCalls);
    }

    @Test
    void e01_putIfAbsentKeepsTheFirstValue() {
        var rates = new E01ConcurrentHashMapBasics.FirstRateWins();
        assertTrue(rates.offer("EURUSD", new BigDecimal("1.08")));
        assertFalse(rates.offer("EURUSD", new BigDecimal("1.50")));
        assertEquals(new BigDecimal("1.08"), rates.rate("EURUSD"));

        //Not thread safe version => lost update
        assertTrue(rates.notThreadSafeOffer("AEDUSD", new BigDecimal("3.67")));
        assertFalse(rates.notThreadSafeOffer("AEDUSD", new BigDecimal("3.70")));
        assertEquals(new BigDecimal("3.67"), rates.rate("AEDUSD"));
    }

    @Test
    void e01_notThreadSafeOffer_bothThreadsWin_andOneRateIsLost() throws InterruptedException {
        int threads = 2;
        CountDownLatch threadsLatch = new CountDownLatch(threads);
        CountDownLatch starterLatch = new CountDownLatch(1);
        ExecutorService executorService = Executors.newFixedThreadPool(threads);
        var rates = new E01ConcurrentHashMapBasics.FirstRateWins();

        executorService.execute(() -> {
            try {
                starterLatch.await();
                for (int i = 0; i < 1; i++) {
                    rates.notThreadSafeOffer("AEDUSD", new BigDecimal("3.67"));
                }

                threadsLatch.countDown();
                for (int i = 0; i < 10000; i++) {
                    rates.notThreadSafeOffer("AEDUSD", new BigDecimal("3.70"));
                }

                threadsLatch.countDown();
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        });

        starterLatch.countDown();
        executorService.shutdown();
        executorService.awaitTermination(10, TimeUnit.SECONDS);
        BigDecimal stored = rates.rate("AEDUSD");
        assertTrue(stored.equals(new BigDecimal("3.67")) || stored.equals(new BigDecimal("3.70")));
    }


    @Test
    void e02_simpleListener() {
        var bus = new E02CopyOnWriteListeners();
        List<String> received = new ArrayList<>();
        bus.subscribe(event -> received.add("one:" + event));
        bus.subscribe(event -> received.add("two:" + event));
        bus.subscribe(event -> received.add("three:" + event));
        bus.publish("P1");
        bus.publish("P2");
        assertEquals(List.of("one:P1", "two:P1", "three:P1", "one:P2", "two:P2", "three:P2"), received);
        assertEquals(3, bus.size());
    }

    @Test
    void e02_listenerCanUnsubscribeItselfWhileBeingNotified() {
        var bus = new E02CopyOnWriteListeners();
        List<String> received = new ArrayList<>();
        AtomicReference<Consumer<String>> once = new AtomicReference<>();
        once.set(event -> {
            received.add("once:" + event);
            bus.unsubscribe(once.get());               // allowed: the loop walks a snapshot (لقطة متسقة للحالة في لحظة واحدة)
        });
        bus.subscribe(once.get());
        bus.subscribe(event -> received.add("always:" + event));

        // first publish P1 for accept on "once.get()" above will unsubscribe it.
        // next publish P2 will have just one listener "always"
        bus.publish("P1");
        bus.publish("P2");
        assertEquals(List.of("once:P1", "always:P1", "always:P2"), received);
        assertEquals(1, bus.size());
    }

    @Test
    void e03_producerAndConsumerHandOffEverythingInOrder() throws Exception {
        List<String> payments = IntStream.rangeClosed(1, 2000000).mapToObj(i -> "P" + i).toList();
        assertEquals(payments, E03BlockingQueuePipeline.run(payments),
                "FIFO, nothing lost, through a queue of 2 items as capacity.");
    }

    @Test
    void e04_manyWritersNoLostEvents() {
        var audit = new E04ConcurrentLinkedQueueAudit();
        AtomicInteger seq = new AtomicInteger();
        manyThreads(5_000, () -> audit.log("event-" + seq.incrementAndGet()));
        List<String> drained = audit.drain();
        assertEquals(5_000, drained.size());
        assertEquals(5_000, new HashSet<>(drained).size(), "each event exactly once");
        assertTrue(audit.drain().isEmpty(), "drain empties the queue");
    }

    @Test
    void e05_sortedBestPriceAndRange() {
        var book = new E05ConcurrentSkipListOrderBook();
        book.addAsk(10_100, 5);
        book.addAsk(10_050, 2);
        book.addAsk(10_200, 7);
        book.addAsk(10_050, 1);

        assertEquals(10_050L, book.bestAsk());
        assertEquals(10_200, book.worstAsk());
        assertEquals(8, book.quantityUpTo(10_100), "3 at 100.50 + 5 at 101.00");
        assertEquals(12, book.quantityDownTo(10_100), "7 at 102.00 + 5 at 101.00");

        assertNull(new E05ConcurrentSkipListOrderBook().bestAsk());

        book.addAsk(10_070, 2);
        book.addAsk(10_090, 8);
        book.addAsk(10_0950, 6);

        assertNull(new E05ConcurrentSkipListOrderBook().bestAsk());

        assertEquals(3, book.quantityBetween(0, 10_050));
        assertEquals(13, book.quantityBetween(10_050, 10_090));
    }

    @Test
    void e05_concurrentWritersKeepItSorted() {
        var book = new E05ConcurrentSkipListOrderBook();
        AtomicInteger price = new AtomicInteger(20_000);
        manyThreads(1_000, () -> book.addAsk(price.decrementAndGet(), 1));
        assertEquals(19_000L, book.bestAsk());
        assertEquals(1_000, book.quantityUpTo(20_000));
    }

    @Test
    void e06_onlyOneThreadWinsPerEvent() {
        var dedup = new E06ConcurrentSetDedup();
        AtomicInteger winners = new AtomicInteger();
        manyThreads(1000_000, () -> {
            if (dedup.firstTime("EVT-42")) {
                winners.incrementAndGet();
            }
        });
        assertEquals(1, winners.get());
        assertEquals(1, dedup.size());
    }

    @Test
    void e07_uniqueIdsAndExactMetricAfterAllThreadsFinish() {
        var counters = new E07AtomicCounters();
        Set<String> ids = ConcurrentHashMap.newKeySet();
        int times = 12_000_000;

        manyThreads(times, () -> {
            ids.add(counters.newPaymentId());
            counters.markProcessed();
        });

        assertEquals(times, ids.size(), "no duplicate ids");
        assertEquals(times, counters.processedCount(), "exact once all writers have finished");
    }

    @Test
    void e08_urgentFirstThenOldestFirst() throws Exception {
        var queue = new E08PriorityBlockingQueueUrgent();

        queue.submit("normal-1", false);
        queue.submit("urgent-1", true);
        queue.submit("normal-2", false);
        queue.submit("urgent-2", true);

        assertEquals("urgent-1", queue.take());
        assertEquals(List.of("urgent-2", "normal-1", "normal-2"), queue.drainInOrder());
    }

    @Test
    void e08_urgentFirstThenOldestFirst_Concurrently() throws Exception {
        var queue = new E08PriorityBlockingQueueUrgent();

        queue.submit("A1", true);
        queue.submit("A2", true);

        Random random = new Random();
        manyThreads(10, () ->
                {
                    int id = random.nextInt(10000);
                    boolean nextBoolean = id % 2 == 0;
                    queue.submit(String.valueOf(id), nextBoolean);
                }
        );

        assertEquals("A1", queue.take());
        assertEquals("A2", queue.take());

        assertEquals(10, queue.drainInOrder().size());
    }


    @Test
    void e09_totalWhileOtherThreadsAdd() {
        var amounts = new E09SynchronizedWrapper();
        manyThreads(2_000, () -> {
            amounts.add(BigDecimal.ONE);
            amounts.total();                           // iterating safely while others add
        });
        assertEquals(new BigDecimal("2000"), amounts.total());
    }
}
