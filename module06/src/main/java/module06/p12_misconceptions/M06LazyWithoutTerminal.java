package module06.p12_misconceptions;

import java.util.List;
import java.util.stream.Stream;

/**
 * Misconception 6: "The stream runs when I write filter/map."
 *
 * <p><b>Why it fails:</b> intermediate operations (عملية وسيطة كسولة في Stream) only BUILD the pipeline. Nothing executes until a terminal
 * operation ({@code toList}, {@code count}, {@code forEach}, ...). A method that "validates" payments inside
 * {@code map} and returns the stream has validated nothing yet; if the caller never consumes it, invalid
 * payments are never reported.
 *
 * <p><b>Fix:</b> finish the pipeline where the work must happen, and return a result, not a stream.
 *
 * <p><b>Takeaway:</b> streams are lazy; no terminal operation (عملية طرفية تشغّل الـStream) means no work.
 */
public final class M06LazyWithoutTerminal {
    private M06LazyWithoutTerminal() {
    }

    /** BAD: returns a pipeline; the rejection list is empty until someone consumes it. */
    public static Stream<String> badValidate(List<String> ibans, List<String> rejected) {
        return ibans.stream().filter(i -> {
            boolean ok = i.startsWith("DE");
            if (!ok) {
                rejected.add(i);
            }
            return ok;
        });
    }

    /** GOOD: runs now and returns the result. */
    public static List<String> goodValidate(List<String> ibans, List<String> rejected) {
        return badValidate(ibans, rejected).toList();
    }
}
