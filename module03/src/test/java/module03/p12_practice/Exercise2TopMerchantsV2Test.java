package module03.p12_practice;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class Exercise2TopMerchantsV2Test {
    private static BigDecimal d(String s) {
        return new BigDecimal(s);
    }

    @Test
    void exercise2_topKWithDeterministicTies() {
        var txns = List.of(new Exercise2TopMerchantsV2.Spend("cafe", d("5")),
                new Exercise2TopMerchantsV2.Spend("airline", d("400")),
                new Exercise2TopMerchantsV2.Spend("grocer", d("60")),
                new Exercise2TopMerchantsV2.Spend("cafe", d("55")),
                new Exercise2TopMerchantsV2.Spend("bookshop", d("60")),
                new Exercise2TopMerchantsV2.Spend("hotel", d("300")));

        assertEquals(List.of(new Exercise2TopMerchantsV2.Spend("airline", d("400")),
                        new Exercise2TopMerchantsV2.Spend("hotel", d("300")),
                        new Exercise2TopMerchantsV2.Spend("bookshop", d("60"))),
                Exercise2TopMerchantsV2.topK(txns, 3), "cafe (60) and grocer (60) lose the tie to bookshop alphabetically");
        assertEquals(5, Exercise2TopMerchantsV2.topK(txns, 10).size());
        assertThrows(IllegalArgumentException.class, () -> Exercise2TopMerchantsV2.topK(txns, 0));
    }

    @Test
    void exercise2_matchesFullSortOnRandomData() {
        Random rnd = new Random(3);
        List<Exercise2TopMerchantsV2.Spend> txns = new ArrayList<>();
        for (int i = 0; i < 20_000; i++)
            txns.add(new Exercise2TopMerchantsV2.Spend("m" + rnd.nextInt(500), BigDecimal.valueOf(rnd.nextInt(10_000), 2)));
        var top = Exercise2TopMerchantsV2.topK(txns, 10);
        var all = Exercise2TopMerchantsV2.topK(txns, 1_000); // effectively a full sort
        assertEquals(all.subList(0, 10), top);
    }

}
