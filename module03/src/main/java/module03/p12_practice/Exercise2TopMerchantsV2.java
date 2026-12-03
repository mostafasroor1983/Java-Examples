package module03.p12_practice;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Exercise2TopMerchantsV2 {
    public record Spend(String merchant, BigDecimal amount) {
    }

    public static List<Spend> topK(List<Spend> transactions, int k) {
        if (k == 0)
            throw new IllegalArgumentException("K should a positive integer.");

        Map<String, Spend> spendHashMap = new HashMap<>();

        for (Spend spnd : transactions) {
            spendHashMap.merge(spnd.merchant, spnd,
                    (b1, b2) -> new Spend(b1.merchant, b1.amount().add(b2.amount())));
        }

        Comparator<Spend> comparator = (sp1, sp2) -> {
            int amountEquals = sp1.amount().compareTo(sp2.amount);
            int merchantEqual = sp1.merchant().compareTo(sp2.merchant);
            if (amountEquals == 0) {
                if (merchantEqual > 0)
                    return 1;
                else return -1;
            } else {
                if (amountEquals > 0) {
                    return -1;
                } else {
                    return 1;
                }
            }
        };

        return spendHashMap.values()
                .stream()
                .sorted(comparator)
                .limit(k)
                .toList();
    }
}
