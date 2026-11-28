package module02.p10_exercise2;

import module02.p10_exercise2.ConfigHolderBuilder.ConfigHolderV2;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;
import java.util.Map;

import static module02.p10_exercise2.ConfigHolderBuilder.FX_SPREAD_BPS;
import static org.junit.jupiter.api.Assertions.*;

class ConfigHolderBuilderTest {

    @Test
    void testBuilderValidParam() {
        ConfigHolderV2 cfg = ConfigHolderBuilder.withParams(Map.of(FX_SPREAD_BPS, "872")).build();
        assertEquals(1, cfg.getSettingsView().size()); // expected value first
        assertEquals(872, cfg.spreadBps());
    }

    @Test
    void testBuilderInValidParam() {
        // Wrong key: the required setting is missing, so build() fails loudly instead of returning null/stale.
        ConfigHolderBuilder builder = ConfigHolderBuilder.withParams(Map.of("fx.spread.bps2", "82272"));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, builder::build);
        assertTrue(e.getMessage().contains("required"));
    }

    @Test
    void buildersDoNotShareState() {
        // The old static field made the second call return the first call's holder.
        ConfigHolderV2 valid = ConfigHolderBuilder.withParams(Map.of(FX_SPREAD_BPS, "10")).build();
        ConfigHolderBuilder invalid = ConfigHolderBuilder.withParams(Map.of("other", "x"));
        assertThrows(IllegalArgumentException.class, invalid::build);
        assertEquals(10, valid.spreadBps());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "1000", " 25 "})
    void acceptsBoundariesAndTrimmedValues(String bps) {
        assertDoesNotThrow(() -> new ConfigHolderBuilder().param(FX_SPREAD_BPS, bps).build());
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "1001", "82272", "abc", "", "12.5"})
    void rejectsOutOfRangeOrNonNumeric(String bps) {
        ConfigHolderBuilder builder = new ConfigHolderBuilder().param(FX_SPREAD_BPS, bps);
        assertThrows(IllegalArgumentException.class, builder::build); // never NumberFormatException
    }

    @Test
    void holderIsIsolatedFromCallerAndBuilder() {
        Map<String, String> source = new HashMap<>(Map.of(FX_SPREAD_BPS, "25"));
        ConfigHolderBuilder builder = ConfigHolderBuilder.withParams(source);
        ConfigHolderV2 cfg = builder.build();

        source.put(FX_SPREAD_BPS, "999");            // caller mutates its map
        builder.param(FX_SPREAD_BPS, "500");         // builder reused after build
        assertEquals(25, cfg.spreadBps());
        assertThrows(UnsupportedOperationException.class, () -> cfg.getSettingsView().put("x", "y"));
        assertEquals(500, builder.build().spreadBps());
    }

    @Test
    void rejectsNullsAndProvidesDefaults() {
        assertThrows(NullPointerException.class, () -> new ConfigHolderBuilder().param(FX_SPREAD_BPS, null));
        assertThrows(NullPointerException.class, () -> ConfigHolderBuilder.withParams(null));
        assertEquals(25, ConfigHolderV2.defaults().spreadBps());
    }
}
