package minicalypso.core.workflow.rules;

import minicalypso.core.domain.Trade;
import minicalypso.core.workflow.RuleContext;
import minicalypso.core.workflow.WorkflowRule;

import java.math.BigDecimal;
import java.util.List;

/** Cantidad y precio tienen que ser positivos. */
public class CheckAmountsRule implements WorkflowRule {

    @Override
    public boolean check(Trade trade, Trade oldTrade, RuleContext ctx, List<String> messages) {
        boolean ok = true;
        if (trade.getQuantity() == null || trade.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
            messages.add("CheckAmounts: la cantidad tiene que ser mayor a cero");
            ok = false;
        }
        if (trade.getPrice() == null || trade.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            messages.add("CheckAmounts: el precio tiene que ser mayor a cero");
            ok = false;
        }
        return ok;
    }
}
