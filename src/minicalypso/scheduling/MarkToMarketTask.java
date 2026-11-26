package minicalypso.scheduling;

import minicalypso.core.Status;
import minicalypso.core.Trade;
import minicalypso.marketdata.PricingEnv;
import minicalypso.pricer.Pricers;
import minicalypso.service.DSConnection;

import java.time.LocalDate;
import java.util.Map;

/**
 * Valua todos los trades vivos con el Pricing Environment del dia y guarda los
 * resultados (Pricer Measures). En Calypso real: ScheduledTaskPRICING / MARK_TO_MARKET.
 */
public class MarkToMarketTask extends ScheduledTask {

    @Override
    public String getTaskInformation() {
        return "Valua los trades vivos (NPV / devengado)";
    }

    @Override
    public boolean process(LocalDate valDate) {
        DSConnection ds = DSConnection.getDefault();
        PricingEnv env = ds.getPricingEnv();
        int count = 0;
        double fxNpvUsd = 0;
        for (Trade trade : ds.getTrades()) {
            if (!Status.isLive(trade.getStatus())) {
                continue;
            }
            Map<String, Double> m = Pricers.forProduct(trade.getProduct()).price(trade, env, valDate);
            ds.saveMeasures(trade.getId(), m);
            if (m.containsKey("NPV_USD")) {
                fxNpvUsd += m.get("NPV_USD");
            }
            count++;
        }
        report(String.format("%d trades valuados con %s al %s. NPV total de FX: USD %,.2f",
                count, env.getName(), valDate, fxNpvUsd));
        return true;
    }
}
