package module04.p02_chm;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * BAD: a ConcurrentHashMap does not make compound actions atomic.
 * get + put is a check-then-act race; concurrent credits lose updates.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 * </ul>
 */
public final class BrokenBalanceStore {
    private final Map<String, BigDecimal> balances = new ConcurrentHashMap<>();

    public void open(String id, BigDecimal opening) {
        balances.put(id, opening);
    }

    public void credit(String id, BigDecimal amount) {
        BigDecimal current = balances.get(id);   // read
        balances.put(id, current.add(amount));   // write - another thread may have written in between
    }

    public BigDecimal balance(String id) {
        return balances.get(id);
    }
}
