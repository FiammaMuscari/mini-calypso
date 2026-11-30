package minicalypso.workflow.rule;

import minicalypso.core.Trade;
import minicalypso.service.DSConnection;
import minicalypso.workflow.WorkflowRule;

import java.util.List;

/**
 * "No dejar verificar un trade si la contraparte no tiene SDI en TODAS las
 * monedas que mueve el producto". Un forward USD/ARS necesita SDI en USD y en ARS.
 * Es un ejercicio clasico de entrevista.
 */
public class CheckSDITradeRule implements WorkflowRule {

    @Override
    public String getName() { return "CheckSDI"; }

    @Override
    public boolean check(Trade trade, List<String> errors) {
        boolean ok = true;
        for (String ccy : trade.getProduct().getCurrencies()) {
            if (!DSConnection.getDefault().findSDI(trade.getCounterparty(), ccy).isPresent()) {
                errors.add("CheckSDI: " + trade.getCounterparty() + " no tiene SDI en " + ccy);
                ok = false;
            }
        }
        return ok;
    }

    @Override
    public void update(Trade trade) {
        // Solo valida.
    }
}
