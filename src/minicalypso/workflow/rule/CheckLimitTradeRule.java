package minicalypso.workflow.rule;

import minicalypso.core.Trade;
import minicalypso.workflow.WorkflowRule;

import java.util.List;

/**
 * Regla con check + update:
 *  - check: si el monto supera el limite, exige que el trade tenga
 *           la keyword "Approver" (alguien lo aprobo).
 *  - update: marca el trade con la keyword "LimitChecked".
 */
public class CheckLimitTradeRule implements WorkflowRule {
    private final double limit;

    public CheckLimitTradeRule(double limit) {
        this.limit = limit;
    }

    @Override
    public String getName() { return "CheckLimit"; }

    @Override
    public boolean check(Trade trade, List<String> errors) {
        if (trade.getSettlementAmount() > limit && trade.getKeyword("Approver") == null) {
            errors.add(String.format("CheckLimit: monto %,.0f supera el limite %,.0f y no tiene Approver",
                    trade.getSettlementAmount(), limit));
            return false;
        }
        return true;
    }

    @Override
    public void update(Trade trade) {
        trade.addKeyword("LimitChecked", "true");
    }
}
