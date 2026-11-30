package minicalypso.core.workflow.rules;

import minicalypso.core.domain.Trade;
import minicalypso.core.workflow.RuleContext;
import minicalypso.core.workflow.WorkflowRule;

import java.util.List;

/** La contraparte y el libro tienen que existir en los datos de referencia. */
public class CheckCounterpartyRule implements WorkflowRule {

    @Override
    public boolean check(Trade trade, Trade oldTrade, RuleContext ctx, List<String> messages) {
        boolean ok = true;
        if (trade.getCounterparty() == null
                || ctx.services().reference().findLegalEntity(trade.getCounterparty()).isEmpty()) {
            messages.add("CheckCounterparty: la contraparte no existe");
            ok = false;
        }
        if (trade.getBook() == null || ctx.services().reference().findBook(trade.getBook()).isEmpty()) {
            messages.add("CheckCounterparty: el libro no existe");
            ok = false;
        }
        return ok;
    }
}
