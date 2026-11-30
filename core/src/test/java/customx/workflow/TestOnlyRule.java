package customx.workflow;

import minicalypso.core.domain.Trade;
import minicalypso.core.workflow.RuleContext;
import minicalypso.core.workflow.WorkflowRule;

import java.util.List;

/** Regla que solo existe en el paquete del banco: prueba que el loader busca primero en customx. */
public class TestOnlyRule implements WorkflowRule {
    @Override
    public boolean check(Trade trade, Trade oldTrade, RuleContext ctx, List<String> messages) {
        return true;
    }
}
