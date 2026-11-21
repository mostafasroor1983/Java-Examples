package module18.practice;

import module18.practice.Exercise1CardProduct.Feature;
import module18.practice.Exercise1CardProduct.Tier;
import module18.practice.Exercise2LegacyRefactor.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Acceptance tests for the module18 practice exercises. */
class PracticeTest {

    @Test
    void exercise1_builderFactoryAndValidation() {
        var metal = Exercise1CardProduct.builder("METAL_EU", Tier.METAL).monthlyFee("14.99").feature(Feature.LOUNGE_ACCESS)
                .feature(Feature.CASHBACK).build();
        assertTrue(metal.has(Feature.LOUNGE_ACCESS));
        assertEquals("CardProduct[METAL_EU, METAL, fee=14.99/month, features=[LOUNGE_ACCESS, CASHBACK]]", metal.toString());
        var std = Exercise1CardProduct.standardDebit("STD_EU");
        assertEquals(Set.of(Feature.CONTACTLESS), std.features());
        assertThrows(UnsupportedOperationException.class, () -> std.features().add(Feature.CASHBACK), "item 17");
        assertThrows(IllegalArgumentException.class, () -> Exercise1CardProduct.builder("STD2", Tier.STANDARD).monthlyFee("1.00").build());
        assertThrows(IllegalArgumentException.class, () -> Exercise1CardProduct.builder("PLUS1", Tier.PLUS).feature(Feature.LOUNGE_ACCESS).build());
        assertThrows(IllegalArgumentException.class, () -> Exercise1CardProduct.builder("bad code", Tier.PLUS));
        assertThrows(ArithmeticException.class, () -> Exercise1CardProduct.builder("PLUS2", Tier.PLUS).monthlyFee("2.999"));
    }

    @Test
    void exercise1_equalityByBusinessKeyAndNaturalOrder() {
        var a = Exercise1CardProduct.builder("PLUS_EU", Tier.PLUS).monthlyFee("3.99").build();
        var sameCode = Exercise1CardProduct.builder("PLUS_EU", Tier.PLUS).monthlyFee("4.99").build();
        assertEquals(a, sameCode);
        assertEquals(1, new HashSet<>(List.of(a, sameCode)).size());
        var products = new ArrayList<>(List.of(
                Exercise1CardProduct.builder("PREM_EU", Tier.PREMIUM).monthlyFee("7.99").build(),
                Exercise1CardProduct.standardDebit("STD_EU"),
                Exercise1CardProduct.builder("PLUS_UK", Tier.PLUS).monthlyFee("2.99").build(), a));
        Collections.sort(products);
        assertEquals(List.of("STD_EU", "PLUS_UK", "PLUS_EU", "PREM_EU"), products.stream().map(Exercise1CardProduct::code).toList());
    }

    private static Exercise2LegacyRefactor.LegacyCardTxn legacy(int type, String amount, String merchant, String fee, Integer original) {
        var t = new Exercise2LegacyRefactor.LegacyCardTxn();
        t.type = type;
        t.amount = new BigDecimal(amount);
        t.merchant = merchant;
        t.atmFee = fee == null ? null : new BigDecimal(fee);
        t.originalTxn = original;
        return t;
    }

    @Test
    void exercise2_refactoredCodeMatchesLegacyResults() {
        var legacyRows = List.of(legacy(0, "50.00", "shop", null, null), legacy(1, "20.00", "shop", null, 1),
                legacy(2, "100.00", null, "2.50", null), legacy(0, "9.99", "cafe", null, null));
        List<CardTxn> modern = legacyRows.stream().map(Exercise2LegacyRefactor::fromLegacy).toList();
        assertEquals(Exercise2LegacyRefactor.legacyNet(legacyRows), Exercise2LegacyRefactor.net(modern));
        assertEquals(new BigDecimal("-142.49"), Exercise2LegacyRefactor.net(modern));

        BigDecimal[] old = Exercise2LegacyRefactor.legacyTotalsByType(legacyRows);
        Map<Kind, BigDecimal> totals = Exercise2LegacyRefactor.totalsByKind(modern);
        assertEquals(old[0], totals.get(Kind.PURCHASE));
        assertEquals(old[1], totals.get(Kind.REFUND));
        assertEquals(old[2], totals.get(Kind.ATM));
        assertEquals(List.of(Kind.PURCHASE, Kind.REFUND, Kind.ATM), List.copyOf(totals.keySet()), "EnumMap keeps declaration order");
    }

    @Test
    void exercise2_migrationFailsLoudlyWhereLegacyWasSilent() {
        var unknown = legacy(7, "1.00", "x", null, null);
        assertEquals(BigDecimal.ZERO, Exercise2LegacyRefactor.legacyNet(List.of(unknown)), "legacy silently ignored it");
        assertThrows(IllegalArgumentException.class, () -> Exercise2LegacyRefactor.fromLegacy(unknown));
        assertThrows(IllegalArgumentException.class, () -> Exercise2LegacyRefactor.fromLegacy(legacy(1, "1.00", "x", null, null)),
                "refund with null original (the boxed Integer trap)");
    }
}
