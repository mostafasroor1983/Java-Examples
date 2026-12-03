package module04.p01_basics;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

/**
 * Simple example 3: {@link BlockingQueue}, a hand-off between a producer thread and a consumer thread.
 *
 * <p>{@code put} waits while the queue is full (so a fast producer slows down: backpressure (ضغط عكسي: إبطاء المنتج عندما يتأخر المستهلك)) and {@code take}
 * waits while it is empty. A special "poison pill (رسالة إيقاف خاصة تُنهي المستهلك)" value tells the consumer to stop.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BlockingQueue}: {@code put()} blocks when full, {@code take()} blocks when empty, which gives natural backpressure.</li>
 *   <li>Interruption is a polite cancel request; after catching {@code InterruptedException}, restore it with {@code Thread.currentThread().interrupt()}.</li>
 * </ul>
 */
public final class E03BlockingQueuePipeline {
    private E03BlockingQueuePipeline() {
    }

    private static final String STOP = "__STOP__";

    /**
     * Sends {@code payments} through a queue of capacity 2 from a producer thread to a consumer thread.
     *
     * @return the payments in the order the consumer processed them
     */
    public static List<String> run(List<String> payments) throws InterruptedException {
        BlockingQueue<String> queue = new ArrayBlockingQueue<>(2); // small on purpose: the producer must wait
        List<String> processed = new ArrayList<>();

        Thread producer = new Thread(() -> {
            try {
                for (String p : payments) {
                    System.out.println("producer put:" + p);
                    queue.put(p);                      // blocks while 2 items are waiting
                }
                queue.put(STOP);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "producer");

        Thread consumer = new Thread(() -> {
            try {
                while (true) {
                    String p = queue.take();           // blocks while empty
                    System.out.println("consumer take:" + p);

                    if (STOP.equals(p)) {
                        return;
                    }
                    processed.add(p);                  // only this thread touches the list
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "consumer");

        producer.start();
        consumer.start();
        producer.join();
        consumer.join();                               // join() also makes 'processed' visible to us
        return processed;
    }
}
