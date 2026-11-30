package minicalypso.product;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Producto financiero. En Calypso real: com.calypso.tk.core.Product, con
 * cientos de subclases (Bond, FXForward, Swap, Repo, Loan, SimpleMM...).
 *
 * Cada producto sabe describirse y generar sus flujos de fondos.
 * Como se VALUA no lo sabe el producto: eso es trabajo del Pricer.
 */
public abstract class Product {

    public abstract String getType();

    /** Moneda principal. */
    public abstract String getCurrency();

    /** Nominal en la moneda principal. */
    public abstract double getNotional();

    public abstract LocalDate getStartDate();

    public abstract LocalDate getMaturityDate();

    public abstract List<Cashflow> generateCashflows();

    public abstract String describe();

    /** Si el banco pierde plata cuando la contraparte no cumple (cuenta contra el limite de credito). */
    public boolean hasCreditRisk() {
        return true;
    }

    /** Todas las monedas en las que el producto mueve plata (cada una necesita su SDI). */
    public Set<String> getCurrencies() {
        Set<String> result = new TreeSet<>();
        for (Cashflow cf : generateCashflows()) {
            result.add(cf.getCurrency());
        }
        return result;
    }

    /** Fraccion de anio ACT/365: dias reales / 365. Es la convencion de conteo de dias mas simple. */
    public static double yearFraction(LocalDate from, LocalDate to) {
        return ChronoUnit.DAYS.between(from, to) / 365.0;
    }
}
