package minicalypso.core.workflow.rules;

import minicalypso.core.domain.Trade;
import minicalypso.core.workflow.RuleContext;
import minicalypso.core.workflow.WorkflowRule;

import java.util.List;

/**
 * Version base del control de limites: el producto no trae limites, asi que
 * deja pasar todo. Es un punto de extension: cada banco define su politica
 * escribiendo customx.workflow.CheckLimitRule.
 */
public class CheckLimitRule implements WorkflowRule {

    @Override
    public boolean check(Trade trade, Trade oldTrade, RuleContext ctx, List<String> messages) {
        return true;
    }
}
