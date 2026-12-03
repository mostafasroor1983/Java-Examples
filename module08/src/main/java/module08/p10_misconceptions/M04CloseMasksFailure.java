package module08.p10_misconceptions;

/**
 * Misconception 4: "try/finally with close() is the same as try-with-resources."
 *
 * <p><b>Why it fails:</b> if the body throws AND {@code close()} throws, the exception from {@code finally}
 * replaces the original. You see "close failed" and never learn that the export itself broke.
 *
 * <p><b>Fix:</b> try-with-resources. It throws the ORIGINAL exception and attaches the close failure as a
 * suppressed exception (استثناء مكبوت مرفق بالاستثناء الأساسي) ({@code getSuppressed()}), so both are kept.
 *
 * <p><b>Takeaway:</b> for anything {@code AutoCloseable}, try-with-resources is not just shorter, it is correct.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Throwable.getSuppressed()}: secondary exceptions (e.g. from {@code close}) attached to the primary one.</li>
 * </ul>
 */
public final class M04CloseMasksFailure {
    private M04CloseMasksFailure() {
    }

    /** A resource whose close() also fails (e.g. the network is down for both write and close). */
    public static final class ExportFile implements AutoCloseable {
        public void write(String line) {
            throw new IllegalStateException("write failed: disk full");
        }

        @Override
        public void close() {
            throw new IllegalStateException("close failed");
        }
    }

    /** BAD. */
    public static void badExport(String line) {
        ExportFile f = new ExportFile();
        try {
            f.write(line);
        } finally {
            f.close();                      // its exception replaces "disk full"
        }
    }

    /** GOOD. */
    public static void goodExport(String line) {
        try (ExportFile f = new ExportFile()) {
            f.write(line);
        }
    }
}
