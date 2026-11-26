package minicalypso.pricer;

import minicalypso.core.Trade;
import minicalypso.marketdata.PricingEnv;

import java.time.LocalDate;
import java.util.Map;

/**
 * Valua un trade con un Pricing Environment a una fecha y devuelve "Pricer Measures"
 * (NPV, devengado, etc.). En Calypso real: com.calypso.tk.core.Pricer, con una
 * subclase por producto (PricerFXForward, PricerBond, PricerSwap...).
 */
public interface Pricer {
    Map<String, Double> price(Trade trade, PricingEnv env, LocalDate valDate);
}
