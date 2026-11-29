package module01.p07_solid.isp.good;

import java.math.BigDecimal;

/**
 * Role interface (واجهة دور صغيرة متخصصة) for charging a card. Implementations depend only on what they actually do.
 * @see Refunder
 * @see Settler
 */
public interface Charger {
    String charge(String card, BigDecimal amount);
}
