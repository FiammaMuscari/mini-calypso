package minicalypso.workflow.rule;

import minicalypso.core.Trade;
import minicalypso.service.DSConnection;
import minicalypso.workflow.WorkflowRule;

import java.util.List;

/**
 * Regla custom tipica: "no dejar verificar un trade si la contraparte
 * no tiene SDI para esa moneda". Es un ejercicio clasico de entrevista.
 */
public class CheckSDITradeRule implements WorkflowRule {

    @Override
    public String getName() { return "CheckSDI"; }

    @Override
    public boolean check(Trade trade, List<String> errors) {
        boolean hasSdi = DSConnection.getDefault()
                .findSDI(trade.getCounterparty(), trade.getCurrency())
                .isPresent();
        if (!hasSdi) {
            errors.add("CheckSDI: la contraparte " + trade.getCounterparty()
                    + " no tiene SDI en " + trade.getCurrency());
        }
        return hasSdi;
    }

    @Override
    public void update(Trade trade) {
        // Esta regla solo valida, no modifica nada.
    }
}
