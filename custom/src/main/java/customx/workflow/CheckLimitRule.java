package customx.workflow;

import minicalypso.core.domain.Money;
import minicalypso.core.domain.Trade;
import minicalypso.core.workflow.RuleContext;
import minicalypso.core.workflow.WorkflowRule;

import java.math.BigDecimal;
import java.util.List;

/**
 * Politica de limites del banco. Reemplaza a la regla CheckLimit del core
 * (que deja pasar todo) solo por existir con este nombre en customx.workflow.
 *
 * Bloquea el VERIFY si la exposicion con la contraparte en la moneda del
 * trade (trades ya verificados mas este) supera el limite configurado:
 *   rule.CheckLimit.MAX_EXPOSURE.ARS = 1000000000
 * Si no hay limite configurado para esa moneda, tambien rechaza: el banco
 * prefiere frenar un trade antes que operar sin control.
 */
public class CheckLimitRule implements WorkflowRule {

    @Override
    public boolean check(Trade trade, Trade oldTrade, RuleContext ctx, List<String> messages) {
        String ccy = trade.getCurrency();
        String configured = ctx.attribute("MAX_EXPOSURE." + ccy, null);
        if (configured == null) {
            messages.add("CheckLimit: no hay limite configurado en " + ccy);
            return false;
        }
        BigDecimal limit;
        try {
            limit = new BigDecimal(configured);
        } catch (NumberFormatException e) {
            messages.add("CheckLimit: el limite configurado en " + ccy + " no es un numero");
            return false;
        }
        BigDecimal current = ctx.services().trades().verifiedCashExposure(trade.getCounterparty(), ccy, trade.getId());
        BigDecimal total = Money.round(current.add(trade.cashAmount()));
        if (total.compareTo(limit) > 0) {
            messages.add("CheckLimit: la exposicion con " + trade.getCounterparty() + " en " + ccy + " quedaria en "
                    + total.toPlainString() + " y el limite es " + limit.toPlainString());
            return false;
        }
        return true;
    }
}
