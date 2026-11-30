package minicalypso.pricer;

import minicalypso.core.Trade;
import minicalypso.marketdata.PricingEnv;
import minicalypso.product.Loan;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/** Capital pendiente e interes devengado de un prestamo (lo que el cliente le debe al banco). */
public class PricerLoan implements Pricer {

    @Override
    public Map<String, Double> price(Trade trade, PricingEnv env, LocalDate valDate) {
        Loan loan = (Loan) trade.getProduct();
        double accrued = loan.getAccruedInterest(valDate);
        Map<String, Double> measures = new LinkedHashMap<>();
        measures.put("CAPITAL_PENDIENTE", loan.getOutstanding(valDate));
        measures.put("DEVENGADO", accrued);
        measures.put("DEVENGADO_USD", env.toUsd(accrued, loan.getCurrency()));
        return measures;
    }
}
