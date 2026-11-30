package minicalypso.workflow.rule;

import minicalypso.core.Trade;
import minicalypso.service.DSConnection;
import minicalypso.workflow.WorkflowRule;

import java.util.List;

/**
 * "Los trades grandes necesitan la aprobacion de un supervisor" (four-eyes).
 *  - check: si el nominal en USD supera el umbral, exige la keyword "Approver".
 *  - update: deja registrado que se controlo.
 */
public class CheckApprovalTradeRule implements WorkflowRule {
    private final double thresholdUsd;

    public CheckApprovalTradeRule(double thresholdUsd) {
        this.thresholdUsd = thresholdUsd;
    }

    @Override
    public String getName() { return "CheckApproval"; }

    @Override
    public boolean check(Trade trade, List<String> errors) {
        double usd = DSConnection.getDefault().getPricingEnv().toUsd(trade.getNotional(), trade.getCurrency());
        if (usd > thresholdUsd && trade.getKeyword("Approver") == null) {
            errors.add(String.format("CheckApproval: USD %,.0f supera el umbral de USD %,.0f y no tiene Approver",
                    usd, thresholdUsd));
            return false;
        }
        String approver = trade.getKeyword("Approver");
        if (approver != null && approver.equals(trade.getKeyword("EnteredBy"))) {
            errors.add("CheckApproval: el Approver no puede ser quien cargo el trade");
            return false;
        }
        return true;
    }

    @Override
    public void update(Trade trade) {
        trade.addKeyword("ApprovalChecked", "true");
    }
}
