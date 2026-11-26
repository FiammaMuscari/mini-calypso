package minicalypso.pricer;

import minicalypso.core.Trade;
import minicalypso.marketdata.PricingEnv;
import minicalypso.product.FXForward;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Mark-to-market de un forward, visto desde el banco (sin descontar, para simplificar):
 *
 *   Si el banco VENDIO dolares a K y hoy el forward de mercado es F:
 *       NPV = (K - F) x monto      -> si el dolar sube, el banco pierde y el cliente gana
 *   Si el banco COMPRO dolares:
 *       NPV = (F - K) x monto
 */
public class PricerFXForward implements Pricer {

    @Override
    public Map<String, Double> price(Trade trade, PricingEnv env, LocalDate valDate) {
        FXForward fx = (FXForward) trade.getProduct();
        String base = fx.getPrimaryCcy();
        String quote = fx.getQuoteCcy();

        double marketRate = valDate.isBefore(fx.getStartDate())
                ? env.forward(base, quote, valDate, fx.getStartDate())
                : env.spot(base, quote);

        double bankSoldPrimary = fx.isClientBuysPrimary() ? 1 : -1;
        double npvQuote = bankSoldPrimary * (fx.getRate() - marketRate) * fx.getAmount();

        Map<String, Double> measures = new LinkedHashMap<>();
        measures.put("FWD_MERCADO", marketRate);
        measures.put("NPV_" + quote, npvQuote);
        measures.put("NPV_USD", env.toUsd(npvQuote, quote));
        return measures;
    }
}
