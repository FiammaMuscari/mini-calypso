package minicalypso.pricer;

import minicalypso.core.Trade;
import minicalypso.marketdata.PricingEnv;
import minicalypso.product.Product;
import minicalypso.product.TermDeposit;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Interes devengado ("accrual") de un plazo fijo: lo que el banco ya le debe
 * al cliente por los dias transcurridos, aunque todavia no lo pago.
 * Es negativo porque es una deuda del banco.
 */
public class PricerTermDeposit implements Pricer {

    @Override
    public Map<String, Double> price(Trade trade, PricingEnv env, LocalDate valDate) {
        TermDeposit td = (TermDeposit) trade.getProduct();
        double accrued = 0;
        if (!valDate.isBefore(td.getStartDate())) {
            LocalDate end = valDate.isAfter(td.getMaturityDate()) ? td.getMaturityDate() : valDate;
            accrued = -td.getPrincipal() * td.getAnnualRate() * Product.yearFraction(td.getStartDate(), end);
        }
        Map<String, Double> measures = new LinkedHashMap<>();
        measures.put("DEVENGADO", accrued);
        measures.put("DEVENGADO_USD", env.toUsd(accrued, td.getCurrency()));
        return measures;
    }
}
