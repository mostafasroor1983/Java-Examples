package module07.p08_lifecycle;

import java.math.BigDecimal;

/**
 * Commands that move a transaction through its lifecycle. Sealed, so (state, command) pairs can be matched exhaustively.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code sealed ... permits} (Java 17): only the listed types may extend/implement it, so a switch over it can be exhaustive (شمولية: تغطية كل الحالات الممكنة).</li>
 * </ul>
 */
public sealed interface TxCommand {
    record Authorise(String authCode) implements TxCommand { }

    record Capture(BigDecimal amount) implements TxCommand { }

    record Settle() implements TxCommand { }

    record Refund(BigDecimal amount) implements TxCommand { }

    record Reverse() implements TxCommand { }

    record Fail(String reason) implements TxCommand { }
}
