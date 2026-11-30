package minicalypso.marketdata;

import minicalypso.product.Product;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Pricing Environment: los datos de mercado con los que se valua.
 * En Calypso real: com.calypso.tk.marketdata.PricingEnv, que agrupa
 * QuoteSet (cotizaciones), curvas de tasas, superficies de volatilidad
 * y la configuracion de que Pricer usar para cada producto.
 *
 * Aca: un tipo de cambio contra USD y una tasa anual por moneda.
 * VALORES FICTICIOS, solo para el ejemplo.
 */
public class PricingEnv {
    private final String name;
    private final Map<String, Double> unitsPerUsd = new HashMap<>();
    private final Map<String, Double> rates = new HashMap<>();

    public PricingEnv(String name) {
        this.name = name;
        unitsPerUsd.put("USD", 1.0);
    }

    public String getName() { return name; }

    /** Cuantas unidades de la moneda vale 1 USD (ej: ARS -> 1050). */
    public void setSpot(String ccy, double perUsd) { unitsPerUsd.put(ccy, perUsd); }

    public double getUnitsPerUsd(String ccy) {
        Double value = unitsPerUsd.get(ccy);
        if (value == null) {
            throw new IllegalArgumentException("Sin cotizacion para " + ccy);
        }
        return value;
    }

    /** Tasa anual de la moneda (ej: 0.32 = 32%). */
    public void setRate(String ccy, double rate) { rates.put(ccy, rate); }

    public double getRate(String ccy) {
        Double value = rates.get(ccy);
        if (value == null) {
            throw new IllegalArgumentException("Sin tasa para " + ccy);
        }
        return value;
    }

    /** Precio de 1 unidad de base expresado en quote (ej: spot("USD","ARS") = 1050). */
    public double spot(String base, String quote) {
        return getUnitsPerUsd(quote) / getUnitsPerUsd(base);
    }

    /**
     * Tipo de cambio a futuro por paridad de tasas:
     *     forward = spot x (1 + tasa_quote x t) / (1 + tasa_base x t)
     * Por eso si el peso paga mas tasa que el dolar, el dolar futuro es mas caro que el de hoy.
     */
    public double forward(String base, String quote, LocalDate from, LocalDate to) {
        double t = Product.yearFraction(from, to);
        return spot(base, quote) * (1 + getRate(quote) * t) / (1 + getRate(base) * t);
    }

    public double toUsd(double amount, String ccy) {
        return amount / getUnitsPerUsd(ccy);
    }

    public Set<String> getCurrencies() {
        return new TreeSet<>(unitsPerUsd.keySet());
    }
}
